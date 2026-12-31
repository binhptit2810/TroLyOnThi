package com.cohortprep.trolyonthi.courses;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class PersonalArchive {
    private final LectureImageStorage storage;
    private final LectureImageRepository images;
    private final ObjectMapper json;
    private final JdbcTemplate db;

    public PersonalArchive(LectureImageStorage storage, LectureImageRepository images, ObjectMapper json, JdbcTemplate db) {
        this.storage = storage;
        this.images = images;
        this.json = json;
        this.db = db;
    }

    private static final String LESSONS = " FROM chapters l JOIN courses c ON l.course_id=c.id WHERE c.owner_id=?";
    private static final String QUIZZES = " JOIN personal_quizzes p ON p.id=q.quiz_id WHERE p.owner_id=?";
    private static final Map<String,String> FILES = Map.ofEntries(
        Map.entry("profile", "SELECT id,email,display_name,avatar_url,created_at,email_verified_at,policy_version,accepted_at FROM users WHERE id=?"),
        Map.entry("login-methods", "SELECT provider,provider_email,created_at FROM auth_providers WHERE user_id=?"),
        Map.entry("consents", "SELECT provider,notice_version,granted_at,revoked_at FROM ai_consents WHERE user_id=?"),
        Map.entry("usage", "SELECT usage_day,calls_used FROM ai_daily_usage WHERE user_id=?"),
        Map.entry("courses", "SELECT id,name,created_at,updated_at,deleted_at FROM courses WHERE owner_id=?"),
        Map.entry("sessions", "SELECT s.id,s.course_id,s.name,s.deleted_at FROM course_sessions s JOIN courses c ON s.course_id=c.id WHERE c.owner_id=?"),
        Map.entry("lessons", "SELECT l.id,l.course_id,l.session_id,l.name,l.lecture_content,l.lecture_updated_at,l.deleted_at" + LESSONS),
        Map.entry("images", "SELECT id,chapter_id,file_name,content_type FROM lecture_images WHERE chapter_id IN (SELECT l.id" + LESSONS + ")"),
        Map.entry("pet", "SELECT pet_name,species,coat,accessory,dock_edge,dock_percent,visible,skipped FROM student_pets WHERE owner_id=?"),
        Map.entry("study-days", "SELECT study_date FROM study_days WHERE owner_id=?"),
        Map.entry("classes", "SELECT c.id,c.name,c.subject_name,m.member_role,m.joined_at FROM cohort_members m JOIN cohorts c ON c.id=m.cohort_id WHERE m.user_id=?"),
        Map.entry("quizzes", "SELECT id,title,course_id,chapter_id,created_at,retired,draft_answers,draft_index FROM personal_quizzes WHERE owner_id=?"),
        Map.entry("questions", "SELECT q.quiz_id,q.position_index,q.prompt,q.option_a,q.option_b,q.option_c,q.option_d,q.correct_index,q.explanation,q.source_quote FROM quiz_questions q" + QUIZZES + " AND p.bank_set_key IS NULL"),
        Map.entry("attempts", "SELECT q.id,q.quiz_id,q.correct_count,q.submitted_at FROM quiz_attempts q" + QUIZZES),
        Map.entry("answers", "SELECT a.attempt_id,a.position_index,a.selected_index FROM quiz_attempt_answers a JOIN quiz_attempts q ON q.id=a.attempt_id" + QUIZZES),
        Map.entry("shared", "SELECT id,title,status,submitted_at FROM community_quizzes WHERE owner_id=?"),
        Map.entry("contributions", "SELECT id,cohort_id,community_id,chapter_name,prompt,option_a,option_b,option_c,option_d,correct_index,explanation,source_quote,status,submitted_at FROM cohort_questions WHERE author_id=?"),
        Map.entry("reports", "SELECT question_id,reason,created_at,resolution,resolved_at FROM question_reports WHERE reporter_id=?")
    );

    public void write(long owner, OutputStream output) throws IOException {
        try (var zip = new ZipOutputStream(output)) {
            for (var entry : FILES.entrySet()) {
                var rows = db.queryForList(entry.getValue(), owner);
                zip.putNextEntry(new ZipEntry(entry.getKey() + ".json"));
                zip.write(json.writeValueAsBytes(rows));
                zip.closeEntry();
                if (!entry.getKey().equals("images")) continue;
                for (var row : rows) {
                    long id = ((Number) row.get("id")).longValue();
                    var image = images.findByIdAndChapterId(id, ((Number) row.get("chapter_id")).longValue()).orElseThrow();
                    zip.putNextEntry(new ZipEntry("images/" + id));
                    zip.write(storage.read(image));
                    zip.closeEntry();
                }
            }
        }
    }
}
