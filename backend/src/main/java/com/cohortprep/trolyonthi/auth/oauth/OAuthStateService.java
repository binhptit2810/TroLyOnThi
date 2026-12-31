package com.cohortprep.trolyonthi.auth.oauth;

import com.cohortprep.trolyonthi.auth.TokenHashUtils;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.users.AuthProviderType;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OAuthStateService {

    private final OAuthAuthorizationRequestRepository repository;
    private final GoogleOAuthProperties properties;

    public OAuthStateService(
            OAuthAuthorizationRequestRepository repository,
            GoogleOAuthProperties properties
    ) {
        this.repository = repository;
        this.properties = properties;
    }

    public record CreatedState(
            String rawState,
            String stateHash,
            String nonce,
            String codeVerifier,
            String codeChallenge
    ) {
    }

    @Transactional
    public CreatedState createState(OAuthMode mode, Long initiatingUserId, String returnPath,
                                    com.cohortprep.trolyonthi.account.Acceptance accepted) {
        String rawState = TokenHashUtils.generateOpaqueToken(32);
        String stateHash = TokenHashUtils.sha256Hex(rawState);
        String nonce = TokenHashUtils.generateOpaqueToken(24);
        String codeVerifier = TokenHashUtils.generateOpaqueToken(48);
        String codeChallenge = TokenHashUtils.pkceS256Challenge(codeVerifier);

        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(properties.getStateExpiryMinutes() * 60L);

        OAuthAuthorizationRequest entity = new OAuthAuthorizationRequest(
                stateHash,
                AuthProviderType.GOOGLE,
                mode,
                nonce,
                codeVerifier,
                initiatingUserId,
                returnPath,
                expiresAt,
                now
        );
        entity.accept(accepted);
        repository.saveAndFlush(entity);

        return new CreatedState(rawState, stateHash, nonce, codeVerifier, codeChallenge);
    }

    @Transactional
    public OAuthAuthorizationRequest consumeState(String rawState, String cookieStateHash) {
        if (rawState == null || rawState.isBlank() || cookieStateHash == null || cookieStateHash.isBlank()) {
            throw new BadRequestException(
                    "INVALID_OAUTH_STATE",
                    "Phiên xác thực Google không hợp lệ hoặc đã hết hạn. Vui lòng thử lại."
            );
        }

        String computedHash = TokenHashUtils.sha256Hex(rawState);
        if (!TokenHashUtils.constantTimeEquals(computedHash, cookieStateHash)) {
            throw new BadRequestException(
                    "INVALID_OAUTH_STATE",
                    "Trạng thái bảo mật OAuth không khớp với trình duyệt hiện tại. Vui lòng thử đăng nhập lại."
            );
        }

        OAuthAuthorizationRequest authReq = repository.findByStateHash(computedHash)
                .orElseThrow(() -> new BadRequestException(
                        "INVALID_OAUTH_STATE",
                        "Phiên xác thực Google không tồn tại hoặc đã hết hạn. Vui lòng thử lại."
                ));

        Instant now = Instant.now();
        if (authReq.isConsumed() || authReq.isExpired(now)) {
            throw new BadRequestException(
                    "INVALID_OAUTH_STATE",
                    "Phiên xác thực Google đã hết hạn hoặc đã được sử dụng. Vui lòng thử lại."
            );
        }

        int updated = repository.markConsumedIfUnused(authReq.getId(), now);
        if (updated != 1) {
            throw new BadRequestException(
                    "INVALID_OAUTH_STATE",
                    "Phiên xác thực Google đã được sử dụng. Vui lòng thử đăng nhập lại."
            );
        }
        return authReq;
    }

    @Transactional
    public OAuthMode consumeIfPresentOnCancel(String rawState) {
        if (rawState == null || rawState.isBlank()) {
            return OAuthMode.LOGIN;
        }
        String hash = TokenHashUtils.sha256Hex(rawState);
        return repository.findByStateHash(hash)
                .map(req -> {
                    repository.markConsumedIfUnused(req.getId(), Instant.now());
                    return req.getMode();
                })
                .orElse(OAuthMode.LOGIN);
    }
}
