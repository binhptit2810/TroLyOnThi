package com.cohortprep.trolyonthi.auth.oauth;

import com.cohortprep.trolyonthi.auth.TokenHashUtils;
import com.cohortprep.trolyonthi.common.UnauthorizedException;
import com.cohortprep.trolyonthi.users.UserService;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class NimbusGoogleIdTokenVerifier implements GoogleIdTokenVerifier {

    private static final Logger log = LoggerFactory.getLogger(NimbusGoogleIdTokenVerifier.class);
    private static final Set<String> ALLOWED_ISSUERS = Set.of(
            "https://accounts.google.com",
            "accounts.google.com"
    );

    private final GoogleOAuthProperties properties;
    private final JwtDecoder jwtDecoder;

    public NimbusGoogleIdTokenVerifier(
            GoogleOAuthProperties properties,
            JwtDecoder jwtDecoder
    ) {
        this.properties = properties;
        this.jwtDecoder = jwtDecoder;
    }

    @Override
    public GoogleIdentityClaims verify(String rawIdToken, String expectedNonce) {
        if (!properties.isTokenVerificationConfigured()) {
            throw new UnauthorizedException(
                    "GOOGLE_NOT_CONFIGURED",
                    "Tính năng đăng nhập Google chưa được cấu hình trên máy chủ."
            );
        }
        if (!StringUtils.hasText(rawIdToken)) {
            throw new UnauthorizedException("INVALID_GOOGLE_TOKEN", "Mã xác thực Google không hợp lệ.");
        }

        final Jwt jwt;
        try {
            jwt = jwtDecoder.decode(rawIdToken.trim());
        } catch (JwtException ex) {
            // Không ghi raw token vào log để tránh rò rỉ thông tin xác thực
            log.warn("Rejected Google ID token during cryptographic/timestamp verification: {}", ex.getMessage());
            throw new UnauthorizedException(
                    "INVALID_GOOGLE_TOKEN",
                    "Phiên xác thực Google không hợp lệ hoặc đã hết hạn. Vui lòng thử lại."
            );
        }

        // 1. Kiểm tra exp bắt buộc tồn tại và chưa hết hạn
        Instant expiresAt = jwt.getExpiresAt();
        if (expiresAt == null || !expiresAt.isAfter(Instant.now())) {
            throw new UnauthorizedException(
                    "GOOGLE_TOKEN_EXPIRED",
                    "Mã xác thực Google đã hết hạn. Vui lòng đăng nhập lại."
            );
        }

        // 2. Kiểm tra issuer (iss) phải thuộc Google
        String issuer = jwt.getClaimAsString("iss");
        if (!StringUtils.hasText(issuer) || !ALLOWED_ISSUERS.contains(issuer)) {
            log.warn("Rejected Google ID token with invalid issuer: {}", issuer);
            throw new UnauthorizedException(
                    "INVALID_GOOGLE_TOKEN",
                    "Nguồn phát hành mã xác thực Google không hợp lệ."
            );
        }

        // 3. Kiểm tra audience (aud) phải chứa chính xác GOOGLE_OAUTH_CLIENT_ID
        List<String> audience = jwt.getAudience();
        String expectedClientId = properties.getClientId().trim();
        if (audience == null || !audience.contains(expectedClientId)) {
            log.warn("Rejected Google ID token with invalid audience");
            throw new UnauthorizedException(
                    "INVALID_GOOGLE_AUDIENCE",
                    "Mã xác thực Google không khớp với ứng dụng này."
            );
        }

        // 4. Nếu có azp (authorized party) khi nhiều audience, đảm bảo azp khớp clientId
        String azp = jwt.getClaimAsString("azp");
        if (audience.size() > 1 && !expectedClientId.equals(azp)) {
            log.warn("Rejected Google ID token with mismatched azp");
            throw new UnauthorizedException(
                    "INVALID_GOOGLE_AUDIENCE",
                    "Mã xác thực Google không khớp với ứng dụng này."
            );
        }

        // 5. Kiểm tra sub (Google Subject ID bất biến)
        String sub = jwt.getSubject();
        if (!StringUtils.hasText(sub)) {
            throw new UnauthorizedException(
                    "INVALID_GOOGLE_TOKEN",
                    "Thiếu mã định danh tài khoản Google (sub)."
            );
        }

        // 6. Kiểm tra nonce khi thực hiện luồng OAuth2 Authorization Code + PKCE
        String tokenNonce = jwt.getClaimAsString("nonce");
        if (StringUtils.hasText(expectedNonce) && !TokenHashUtils.constantTimeEquals(expectedNonce, tokenNonce)) {
            log.warn("Rejected Google ID token due to nonce mismatch");
            throw new UnauthorizedException(
                    "INVALID_GOOGLE_NONCE",
                    "Phiên xác thực Google không khớp (nonce). Vui lòng thử đăng nhập lại."
            );
        }

        // 7. Kiểm tra email và trạng thái email_verified
        String rawEmail = jwt.getClaimAsString("email");
        String normalizedEmail = UserService.normalizeEmail(rawEmail);
        if (!StringUtils.hasText(normalizedEmail) || !normalizedEmail.contains("@")) {
            throw new UnauthorizedException(
                    "INVALID_GOOGLE_TOKEN",
                    "Không đọc được địa chỉ email hợp lệ từ tài khoản Google."
            );
        }

        boolean emailVerified = parseBooleanClaim(jwt.getClaim("email_verified"));
        String name = jwt.getClaimAsString("name");
        String picture = jwt.getClaimAsString("picture");

        return new GoogleIdentityClaims(
                sub.trim(),
                normalizedEmail,
                emailVerified,
                name,
                picture,
                tokenNonce
        );
    }

    private static boolean parseBooleanClaim(Object value) {
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof String s) {
            return "true".equalsIgnoreCase(s.trim());
        }
        return false;
    }
}
