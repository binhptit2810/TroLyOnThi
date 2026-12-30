package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.common.ConflictException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrashService {
    public enum Kind { COURSE, SESSION, CHAPTER }
    public record Item(Kind kind, long id, long courseId, String name, String parent,
                       Instant expiresAt, boolean blocked) {}

    private static final Duration KEEP = Duration.ofDays(30);
    private final JdbcTemplate db;

    public TrashService(JdbcTemplate db) {
        this.db = db;
    }

    @Transactional(readOnly = true)
    public List<Item> list(long owner) {
        var cutoff = Timestamp.from(Instant.now().minus(KEEP));
        return db.query("""
                SELECT trash_root, id, id AS course_id, name, '' AS parent_name, deleted_at, false AS blocked
                  FROM courses WHERE owner_id=? AND trash_root='COURSE' AND deleted_at>?
                UNION ALL
                SELECT s.trash_root, s.id, c.id, s.name, c.name, s.deleted_at, c.deleted_at IS NOT NULL
                  FROM course_sessions s JOIN courses c ON c.id=s.course_id
                 WHERE c.owner_id=? AND s.trash_root='SESSION' AND s.deleted_at>?
                UNION ALL
                SELECT l.trash_root, l.id, c.id, l.name, concat(c.name, ' / ', s.name), l.deleted_at,
                       (c.deleted_at IS NOT NULL OR s.deleted_at IS NOT NULL)
                  FROM chapters l JOIN courses c ON c.id=l.course_id JOIN course_sessions s ON s.id=l.session_id
                 WHERE c.owner_id=? AND l.trash_root='CHAPTER' AND l.deleted_at>?
                ORDER BY deleted_at DESC
                """, (rs, row) -> new Item(Kind.valueOf(rs.getString(1)), rs.getLong(2), rs.getLong(3),
                rs.getString(4), rs.getString(5), rs.getTimestamp(6).toInstant().plus(KEEP), rs.getBoolean(7)),
                owner, cutoff, owner, cutoff, owner, cutoff);
    }

    @Transactional
    public void restore(long owner, Kind kind, long id) {
        String source = switch (kind) {
            case COURSE -> "SELECT id FROM courses WHERE id=?";
            case SESSION -> "SELECT course_id FROM course_sessions WHERE id=?";
            case CHAPTER -> "SELECT course_id FROM chapters WHERE id=?";
        };
        if (db.queryForList("SELECT id FROM courses WHERE owner_id=? AND id=(" + source + ") FOR UPDATE",
                Long.class, owner, id).isEmpty()) throw missing();
        var item = list(owner).stream().filter(i -> i.kind() == kind && i.id() == id)
                .findFirst().orElseThrow(this::missing);
        if (item.blocked()) {
            throw new ConflictException("TRASH_PARENT", "Hãy khôi phục môn hoặc buổi học trước.");
        }
        changeTree(kind, id, null);
    }

    private ResourceNotFoundException missing() {
        return new ResourceNotFoundException("TRASH_NOT_FOUND", "Nội dung không còn trong thùng rác.");
    }

    // Caller has checked ownership and locked the course in the same transaction.
    void remove(Kind kind, long id) {
        changeTree(kind, id, Timestamp.from(Instant.now()));
    }

    // Only restore descendants removed with this root, never earlier independent deletions.
    private void changeTree(Kind kind, long id, Timestamp removed) {
        if (kind == Kind.COURSE) change("courses", "id", kind, id, removed);
        if (kind != Kind.CHAPTER) {
            change("course_sessions", kind == Kind.COURSE ? "course_id" : "id", kind, id, removed);
        }
        String column = switch (kind) {
            case COURSE -> "course_id";
            case SESSION -> "session_id";
            case CHAPTER -> "id";
        };
        change("chapters", column, kind, id, removed);
    }

    private void change(String table, String column, Kind kind, long id, Timestamp removed) {
        String update = "UPDATE " + table + " SET deleted_at=?, trash_root=? WHERE " + column + "=?";
        if (removed == null) {
            db.update(update + " AND trash_root=?", null, null, id, kind.name());
        } else {
            db.update(update + " AND deleted_at IS NULL", removed, kind.name(), id);
        }
    }

    @Scheduled(cron = "0 20 * * * *")
    @Transactional
    public void purge() {
        Timestamp cutoff = Timestamp.from(Instant.now().minus(KEEP));
        db.update("DELETE FROM courses WHERE deleted_at<=?", cutoff);
        db.update("DELETE FROM course_sessions WHERE deleted_at<=?", cutoff);
        db.update("DELETE FROM chapters WHERE deleted_at<=?", cutoff);
    }
}
