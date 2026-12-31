package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.UnauthorizedException;
import com.yubico.webauthn.*;
import com.yubico.webauthn.data.*;
import com.yubico.webauthn.exception.AssertionFailedException;
import com.yubico.webauthn.exception.RegistrationFailedException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminPasskeys {
    private static final String LOGIN = AdminPasskeys.class.getName() + ".login";
    private static final String REGISTER = AdminPasskeys.class.getName() + ".register";
    private static final long TIMEOUT = 180_000;
    private final JdbcTemplate db;
    private final PasskeyRepository keys;
    private final AdminFactor factor;
    private final RelyingParty rp;
    private final SecureRandom random = new SecureRandom();

    public record Device(long id, Instant createdAt, Instant lastUsedAt) {}
    public record Options(String json) {}
    private record Pending(long user, long version, Instant expires, Object options, AtomicBoolean used) {}

    AdminPasskeys(JdbcTemplate db, PasskeyRepository keys, AdminFactor factor,
                  @Value("${APP_FRONTEND_BASE_URL:http://localhost:3000}") String baseUrl) {
        this.db = db;
        this.keys = keys;
        this.factor = factor;
        // Never derive the relying party or allowed origins from client-controlled headers.
        URI origin = URI.create(baseUrl.strip());
        String host = origin.getHost();
        boolean secure = "https".equals(origin.getScheme())
                || ("http".equals(origin.getScheme()) && "localhost".equals(host));
        rp = !secure || host == null || origin.getUserInfo() != null ? null : RelyingParty.builder()
                .identity(RelyingPartyIdentity.builder().id(host).name("Trợ lý ôn thi").build())
                .credentialRepository(keys).origins(Set.of(origin.getScheme() + "://" + origin.getAuthority()))
                .allowOriginPort(false).allowOriginSubdomain(false).validateSignatureCounter(true).build();
    }

    public List<Device> devices(long user) {
        return db.query("SELECT id,created_at,last_used_at FROM admin_passkeys WHERE user_id=? ORDER BY id",
                (rs, i) -> new Device(rs.getLong(1), rs.getTimestamp(2).toInstant(),
                        rs.getTimestamp(3) == null ? null : rs.getTimestamp(3).toInstant()), user);
    }

    private void store(HttpServletRequest request, String name, UserPrincipal user, Object options) {
        request.getSession().setAttribute(name, new Pending(user.getId(), user.getSessionVersion(),
                Instant.now().plusMillis(TIMEOUT), options, new AtomicBoolean()));
    }

    private <T> T consume(HttpServletRequest request, String name, UserPrincipal user, Class<T> type) {
        var session = request.getSession(false);
        if (rp == null || session == null || !(session.getAttribute(name) instanceof Pending pending)
                || pending.user() != user.getId() || pending.version() != user.getSessionVersion()
                || !pending.expires().isAfter(Instant.now()) || !type.isInstance(pending.options())
                || !pending.used().compareAndSet(false, true)) throw denied();
        session.removeAttribute(name);
        return type.cast(pending.options());
    }

    private void lock(UserPrincipal user) {
        if (db.queryForList("""
                SELECT u.id FROM users u JOIN admin_totp t ON t.user_id=u.id
                WHERE u.id=? AND u.session_version=? AND u.role='ADMIN' AND u.status='ACTIVE' FOR UPDATE
                """, Long.class, user.getId(), user.getSessionVersion()).isEmpty()) throw denied();
    }

    @Transactional
    public Options beginRegistration(UserPrincipal user, HttpServletRequest request) {
        if (rp == null) throw new BadRequestException("PASSKEY_ORIGIN", "Passkey cần HTTPS hoặc localhost.");
        lock(user);
        String username = user.getEmail();
        if (keys.getCredentialIdsForUsername(username).size() >= 5) throw limit();
        var handle = keys.getUserHandleForUsername(username).orElseGet(() -> {
            byte[] bytes = new byte[32];
            random.nextBytes(bytes);
            return new ByteArray(bytes);
        });
        var options = rp.startRegistration(StartRegistrationOptions.builder()
                .user(UserIdentity.builder().name(user.getEmail()).displayName(user.getDisplayName()).id(handle).build())
                .authenticatorSelection(AuthenticatorSelectionCriteria.builder()
                        .residentKey(ResidentKeyRequirement.REQUIRED).userVerification(UserVerificationRequirement.REQUIRED).build())
                .hints("hybrid").timeout(TIMEOUT).build());
        store(request, REGISTER, user, options);
        try {
            return new Options(options.toCredentialsCreateJson());
        } catch (IOException e) {
            throw denied();
        }
    }

    @Transactional
    public void register(UserPrincipal user, String code, String response, HttpServletRequest request) {
        lock(user);
        factor.verify(user, code, request);
        var options = consume(request, REGISTER, user, PublicKeyCredentialCreationOptions.class);
        var handle = options.getUser().getId();
        String username = user.getEmail();
        if (keys.getCredentialIdsForUsername(username).size() >= 5) throw limit();
        if (!keys.getUserHandleForUsername(username).orElse(handle).equals(handle)) throw denied();
        try {
            var result = rp.finishRegistration(FinishRegistrationOptions.builder().request(options)
                    .response(PublicKeyCredential.parseRegistrationResponseJson(response)).build());
            if (!result.isUserVerified()) throw denied();
            db.update("""
                    INSERT INTO admin_passkeys(user_id,credential_id,user_handle,public_key_cose,signature_count)
                    VALUES(?,?,?,?,?)
                    """, user.getId(), result.getKeyId().getId().getBytes(), handle.getBytes(),
                    result.getPublicKeyCose().getBytes(), result.getSignatureCount());
        } catch (IOException | RegistrationFailedException | IllegalArgumentException ex) {
            throw denied();
        }
    }

    @Transactional
    public void remove(UserPrincipal user, long id, String code, HttpServletRequest request) {
        lock(user);
        factor.verify(user, code, request);
        if (db.update("DELETE FROM admin_passkeys WHERE user_id=? AND id=?", user.getId(), id) != 1) throw denied();
    }

    public String beginLogin(UserPrincipal user, HttpServletRequest request) {
        String username = user.getEmail();
        if (rp == null || keys.getCredentialIdsForUsername(username).isEmpty()) return null;
        var options = rp.startAssertion(StartAssertionOptions.builder().username(username)
                .userVerification(UserVerificationRequirement.REQUIRED).hints("hybrid").timeout(TIMEOUT).build());
        store(request, LOGIN, user, options);
        try {
            return options.toCredentialsGetJson();
        } catch (IOException ex) {
            return null; // Code login remains available.
        }
    }

    @Transactional
    public void verify(UserPrincipal user, String response, HttpServletRequest request) {
        lock(user);
        var options = consume(request, LOGIN, user, AssertionRequest.class);
        try {
            var result = rp.finishAssertion(FinishAssertionOptions.builder().request(options)
                    .response(PublicKeyCredential.parseAssertionResponseJson(response)).build());
            if (!result.isSuccess() || !result.isUserVerified()
                    || !user.getEmail().equals(result.getUsername())) throw denied();
            if (db.update("""
                    UPDATE admin_passkeys SET signature_count=?,last_used_at=CURRENT_TIMESTAMP
                    WHERE user_id=? AND credential_id=? AND user_handle=?
                    """, result.getSignatureCount(), user.getId(), result.getCredentialId().getBytes(),
                    result.getUserHandle().getBytes()) != 1) throw denied();
        } catch (IOException | AssertionFailedException | IllegalArgumentException ex) {
            throw denied();
        }
    }

    private static BadRequestException limit() {
        return new BadRequestException("PASSKEY_LIMIT", "Bạn đã có 5 Passkey. Hãy gỡ một khóa trước khi thêm.");
    }

    private static UnauthorizedException denied() {
        return new UnauthorizedException("PASSKEY_INVALID", "Không xác minh được Passkey. Hãy thử lại hoặc dùng mã xác thực.");
    }
}
