package com.cohortprep.trolyonthi.admin;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAudit {
    public record Entry(long id, long actorId, String action, long targetId, Instant occurredAt) {}
    private final JdbcTemplate db;

    public AdminAudit(JdbcTemplate db) { this.db = db; }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(long actor, String action, long target) {
        db.update("INSERT INTO admin_audit(actor_id,action_name,target_id,occurred_at) VALUES(?,?,?,?)",
                actor, action, target, Timestamp.from(Instant.now()));
    }

    public List<Entry> recent(long before) {
        return db.query("""
                SELECT id,actor_id,action_name,target_id,occurred_at FROM admin_audit
                WHERE id < ? ORDER BY id DESC LIMIT 25
                """, (rs, n) -> new Entry(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getLong(4),
                rs.getTimestamp(5).toInstant()), before);
    }
}
