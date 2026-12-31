package com.cohortprep.trolyonthi.account;

import com.cohortprep.trolyonthi.common.BadRequestException;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiConsent {
    private static final String VERSION = "ai-1";
    private static final Map<String, String> MODELS = Map.of(
            "gemini-3.1-flash-lite", "Google Gemini", "openai/gpt-oss-120b", "Groq", "grok-4.7", "xAI");
    private final JdbcTemplate db;

    public AiConsent(JdbcTemplate db) { this.db = db; }

    public record Settings(Acceptance acceptance, Map<String,String> models, List<String> allowed) {}

    public Settings settings(long user, Acceptance acceptance) {
        return new Settings(acceptance, MODELS, db.queryForList("""
                SELECT DISTINCT provider FROM ai_consents WHERE user_id=? AND revoked_at IS NULL AND notice_version=?
                """, String.class, user, VERSION));
    }

    private static BadRequestException denied() {
        return new BadRequestException("AI_CONSENT_REQUIRED", "Hãy xác nhận quyền chia sẻ dữ liệu với nhà cung cấp AI.");
    }

    public static void require(JdbcTemplate db, long user, String model, String once) {
        String provider = MODELS.get(model);
        if (provider == null) throw denied();
        if (VERSION.equals(once)) return;
        if (db.queryForList("""
                SELECT id FROM ai_consents WHERE user_id=? AND provider=? AND notice_version=?
                AND revoked_at IS NULL FOR UPDATE
                """, Long.class, user, provider, VERSION).isEmpty()) throw denied();
    }

    @Transactional
    public void remember(long user, String provider, String version) {
        if (provider == null || !MODELS.containsValue(provider) || !VERSION.equals(version)) throw denied();
        db.update("INSERT INTO ai_consents(user_id,provider,notice_version,granted_at) VALUES(?,?,?,CURRENT_TIMESTAMP)",
                user, provider, VERSION);
    }

    @Transactional
    public void revoke(long user, String provider) {
        db.update("UPDATE ai_consents SET revoked_at=CURRENT_TIMESTAMP WHERE user_id=? AND provider=? AND revoked_at IS NULL",
                user, provider);
    }
}
