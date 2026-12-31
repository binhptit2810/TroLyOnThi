package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.common.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminFactor {
    public record Setup(String setupKey, List<String> backupCodes, String passkeyOptions) {
        Setup(String setupKey, List<String> backupCodes) { this(setupKey, backupCodes, null); }
    }
    private record Enrollment(long user, long version, Instant expires, String seed, List<String> hashes) {}
    private record Factor(String sealed, long lastStep) {}
    private static final String PENDING = AdminFactor.class.getName();
    private final SecureRandom random = new SecureRandom();
    private final JdbcTemplate db;
    private final AdminKey key;

    AdminFactor(JdbcTemplate db, AdminKey key) {
        this.db = db;
        this.key = key;
    }

    Setup begin(UserPrincipal principal, HttpServletRequest request) {
        long user = principal.getId();
        if (db.queryForObject("SELECT COUNT(*) FROM admin_totp WHERE user_id=?", Integer.class, user) > 0) {
            return new Setup(null, List.of());
        }
        byte[] seed = new byte[20];
        random.nextBytes(seed);
        var codes = IntStream.range(0, 8).mapToObj(i -> TokenHashUtils.generateOpaqueToken(15)).toList();
        var enrollment = new Enrollment(user, principal.getSessionVersion(), Instant.now().plusSeconds(300),
                HexFormat.of().formatHex(seed), codes.stream().map(TokenHashUtils::sha256Hex).toList());
        request.getSession().setAttribute(PENDING, enrollment);
        return new Setup(base32(seed), codes);
    }

    @Transactional
    public void verify(UserPrincipal principal, String raw, HttpServletRequest request) {
        if (raw == null || raw.isBlank()) throw denied();
        String code = raw.strip();
        long user = principal.getId();
        long version = db.queryForObject("SELECT session_version FROM users WHERE id=? FOR UPDATE", Long.class, user);
        if (version != principal.getSessionVersion()) throw denied();
        var factors = db.query("SELECT encrypted_seed,last_step FROM admin_totp WHERE user_id=? FOR UPDATE",
                (rs, n) -> new Factor(rs.getString(1), rs.getLong(2)), user);
        if (factors.isEmpty()) {
            var session = request.getSession(false);
            if (session == null || !(session.getAttribute(PENDING) instanceof Enrollment setup)
                    || setup.user() != user || setup.version() != version || !setup.expires().isAfter(Instant.now())) {
                throw denied();
            }
            long step = match(setup.seed(), code, -1);
            db.update("INSERT INTO admin_totp(user_id, encrypted_seed, last_step) VALUES(?,?,?)",
                    user, key.seal(user, setup.seed()), step);
            for (var hash : setup.hashes()) {
                db.update("INSERT INTO admin_recovery_codes(user_id,code_hash) VALUES(?,?)", user, hash);
            }
        } else if (code.matches("[0-9]{6}")) {
            var factor = factors.getFirst();
            long step = match(key.open(user, factor.sealed()), code, factor.lastStep());
            db.update("UPDATE admin_totp SET last_step=? WHERE user_id=?", step, user);
        } else if (db.update("DELETE FROM admin_recovery_codes WHERE user_id=? AND code_hash=?",
                user, TokenHashUtils.sha256Hex(code)) != 1) {
            throw denied();
        }
        var session = request.getSession(false);
        if (session != null) session.removeAttribute(PENDING);
    }

    private static UnauthorizedException denied() {
        return new UnauthorizedException("ADMIN_FACTOR_INVALID", "Mã không hợp lệ hoặc đã dùng. Nếu thiết lập quá 5 phút, hãy bắt đầu lại.");
    }

    private static long match(String hex, String code, long lastStep) {
        byte[] seed = HexFormat.of().parseHex(hex);
        long now = Instant.now().getEpochSecond() / 30;
        for (long step = now - 1; step <= now + 1; step++) {
            if (step > lastStep && TokenHashUtils.constantTimeEquals(totp(seed, step), code)) return step;
        }
        throw denied();
    }

    // RFC 6238 with the six-digit authenticator app profile.
    static String totp(byte[] seed, long step) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(seed, "HmacSHA1"));
            byte[] result = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
            int offset = result[result.length - 1] & 15;
            int value = ByteBuffer.wrap(result, offset, 4).getInt() & 0x7fffffff;
            return String.format(Locale.ROOT, "%06d", value % 1_000_000);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    // The enrollment seed always contains exactly 160 bits.
    static String base32(byte[] seed) {
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        var text = new StringBuilder();
        int buffer = 0, bits = 0;
        for (byte b : seed) {
            buffer = (buffer << 8) | (b & 255);
            bits += 8;
            while (bits >= 5) {
                bits -= 5;
                text.append(alphabet.charAt((buffer >>> bits) & 31));
            }
        }
        return text.toString();
    }
}
