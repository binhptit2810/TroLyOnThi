package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.users.User;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContributionPrivacy {
    private final JdbcTemplate db;
    private static final List<String> TEXT = List.of("prompt", "option_a", "option_b", "option_c", "option_d", "explanation");

    public ContributionPrivacy(JdbcTemplate db) { this.db = db; }

    @Transactional(propagation = Propagation.MANDATORY)
    public void detach(User user) {
        long userId = user.getId();
        Pattern identifiers = Pattern.compile("(?iu)" + Pattern.quote(user.getEmail())
                + "|(?<![\\p{L}\\d])" + Pattern.quote(user.getDisplayName()) + "(?![\\p{L}\\d])"
                + "|[\\w.+-]+@[\\w.-]+|(?:\\+84|0)(?:[ .-]?\\d){9,10}(?!\\d)");
        var review = new HashSet<Long>();
        var ids = new HashSet<Long>();
        for (var set : db.queryForList("SELECT id,title FROM community_quizzes WHERE owner_id=? AND status='PUBLISHED' FOR UPDATE", userId)) {
            long id = number(set, "id");
            if (redact(identifiers, "community_quizzes", set, "title")) review.add(id);
        }
        for (var q : db.queryForList("SELECT * FROM cohort_questions WHERE author_id=? FOR UPDATE", userId)) {
            long id = number(q, "id");
            ids.add(id);
            if (!"PUBLISHED".equals(q.get("status"))) continue;
            boolean sensitive = scrub(identifiers, "cohort_questions", q);
            sensitive |= redact(identifiers, "cohort_questions", q, "chapter_name");
            if (sensitive && q.get("community_id") != null) review.add(number(q, "community_id"));
            db.update("""
                    UPDATE cohort_questions SET author_id=NULL,feedback=NULL,source_quote='Trích dẫn đã được gỡ',status=?
                    WHERE id=?
                    """, sensitive ? "PENDING" : "PUBLISHED", id);
        }
        db.update("""
                UPDATE community_quizzes SET owner_id=NULL,source_quiz_id=NULL,original_id=NULL,feedback=NULL
                WHERE owner_id=? AND status='PUBLISHED'
                """, userId);
        for (long id : review) {
            db.update("UPDATE community_quizzes SET status='PENDING',revision=revision+1 WHERE id=?", id);
            db.update("UPDATE cohort_questions SET status='PENDING' WHERE community_id=?", id);
        }
        for (var report : db.queryForList("SELECT id,reason FROM question_reports WHERE reporter_id=? FOR UPDATE", userId)) {
            redact(identifiers, "question_reports", report, "reason");
        }
        db.update("UPDATE question_reports SET reporter_id=NULL WHERE reporter_id=?", userId);
        if (!ids.isEmpty()) snapshots(ids, identifiers);
    }

    // A saved practice copy can mix authors and revisions. Match by original id at the same position.
    private void snapshots(Set<Long> ids, Pattern identifiers) {
        long cursor = 0;
        while (true) {
            var page = db.queryForList("""
                    SELECT id,bank_set_key,title,source_name FROM personal_quizzes
                    WHERE bank_set_key IS NOT NULL AND id>? ORDER BY id LIMIT 200
                    """, cursor);
            if (page.isEmpty()) return;
            for (var quiz : page) {
                cursor = number(quiz, "id");
                var order = BankDto.questionIds((String) quiz.get("bank_set_key"));
                if (Collections.disjoint(order, ids)) continue;
                redact(identifiers, "personal_quizzes", quiz, "title");
                redact(identifiers, "personal_quizzes", quiz, "source_name");
                for (var copy : db.queryForList("SELECT * FROM quiz_questions WHERE quiz_id=?", cursor)) {
                    int position = ((Number) copy.get("position_index")).intValue();
                    if (!ids.contains(order.get(position))) continue;
                    scrub(identifiers, "quiz_questions", copy);
                    db.update("UPDATE quiz_questions SET source_quote='' WHERE id=?", number(copy, "id"));
                }
            }
        }
    }

    private long number(Map<String,Object> row, String key) {
        return ((Number) row.get(key)).longValue();
    }

    private boolean scrub(Pattern pattern, String table, Map<String,Object> row) {
        boolean changed = false;
        for (String column : TEXT) changed |= redact(pattern, table, row, column);
        return changed;
    }

    // Table and column names are internal constants only.
    private boolean redact(Pattern pattern, String table, Map<String,Object> row, String column) {
        String text = (String) row.get(column);
        if (text == null || !pattern.matcher(text).find()) return false;
        db.update("UPDATE " + table + " SET " + column + "=? WHERE id=?",
                pattern.matcher(text).replaceAll("…"), number(row, "id"));
        return true;
    }
}
