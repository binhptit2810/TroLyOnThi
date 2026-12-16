package com.cohortprep.trolyonthi.auth.oauth;

import com.cohortprep.trolyonthi.auth.TokenHashUtils;
import com.cohortprep.trolyonthi.auth.oauth.dto.LinkChallengeInfoResponse;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.UnauthorizedException;
import com.cohortprep.trolyonthi.users.AuthProviderType;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserRole;
import com.cohortprep.trolyonthi.users.UserService;
import com.cohortprep.trolyonthi.users.UserStatus;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountLinkChallengeService {

    private static final int MAX_ATTEMPTS = 5;

    private final AccountLinkChallengeRepository repository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final GoogleOAuthProperties properties;

    public AccountLinkChallengeService(
            AccountLinkChallengeRepository repository,
            UserService userService,
            PasswordEncoder passwordEncoder,
            GoogleOAuthProperties properties
    ) {
        this.repository = repository;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    public record CreatedChallenge(String rawToken, Instant expiresAt) {
    }

    @Transactional
    public CreatedChallenge createChallenge(User targetUser, GoogleIdentityClaims claims) {
        String rawToken = TokenHashUtils.generateOpaqueToken(32);
        String tokenHash = TokenHashUtils.sha256Hex(rawToken);
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(properties.getLinkChallengeExpiryMinutes() * 60L);

        AccountLinkChallenge challenge = new AccountLinkChallenge(
                tokenHash,
                targetUser.getId(),
                AuthProviderType.GOOGLE,
                claims.sub(),
                claims.email(),
                claims.emailVerified(),
                claims.name(),
                claims.picture(),
                MAX_ATTEMPTS,
                expiresAt,
                now
        );
        repository.saveAndFlush(challenge);
        return new CreatedChallenge(rawToken, expiresAt);
    }

    @Transactional(readOnly = true)
    public LinkChallengeInfoResponse getChallengeInfo(String rawToken) {
        AccountLinkChallenge challenge = loadActiveChallenge(rawToken);
        User targetUser = userService.getById(challenge.getTargetUserId());
        if (targetUser.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("ACCOUNT_DISABLED", "Tài khoản này hiện đang bị vô hiệu hóa.");
        }
        String message = targetUser.isEmailVerified()
                ? "Email này đã được đăng ký bằng mật khẩu. Vui lòng nhập mật khẩu hiện tại để xác minh quyền sở hữu và liên kết tài khoản Google."
                : "Email này đã được đăng ký trước đó nhưng chưa xác thực. Để bảo vệ tài khoản khỏi nguy cơ chiếm đoạt, vui lòng nhập đúng mật khẩu đã đăng ký để xác minh quyền sở hữu trước khi liên kết.";

        return new LinkChallengeInfoResponse(
                challenge.getProvider().name(),
                targetUser.getEmail(),
                challenge.getProviderEmail(),
                targetUser.isEmailVerified(),
                challenge.getExpiresAt(),
                message
        );
    }

    @Transactional(noRollbackFor = {UnauthorizedException.class, BadRequestException.class})
    public User verifyPasswordAndLink(String rawToken, String rawPassword) {
        AccountLinkChallenge challenge = loadActiveChallenge(rawToken);
        User targetUser = userService.getById(challenge.getTargetUserId());

        if (targetUser.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("ACCOUNT_DISABLED", "Tài khoản của bạn hiện đang bị vô hiệu hóa.");
        }
        if (targetUser.getRole() != UserRole.STUDENT) {
            throw new ForbiddenException("OAUTH_ROLE_NOT_ALLOWED", "Tài khoản quản trị không hỗ trợ liên kết Google.");
        }
        if (!targetUser.hasPassword()) {
            throw new BadRequestException(
                    "LOCAL_PASSWORD_NOT_SET",
                    "Tài khoản hiện tại chưa có mật khẩu để xác minh liên kết."
            );
        }

        if (!passwordEncoder.matches(rawPassword, targetUser.getPasswordHash())) {
            challenge.incrementAttempts();
            repository.saveAndFlush(challenge);
            int remaining = Math.max(0, challenge.getMaxAttempts() - challenge.getAttempts());
            if (remaining == 0) {
                repository.markConsumedIfUnused(challenge.getId(), Instant.now());
                throw new BadRequestException(
                        "LINK_CHALLENGE_MAX_ATTEMPTS",
                        "Bạn đã nhập sai mật khẩu quá số lần cho phép. Vui lòng thực hiện đăng nhập Google lại từ đầu."
                );
            }
            throw new UnauthorizedException(
                    "INVALID_CREDENTIALS",
                    "Mật khẩu không chính xác. Bạn còn " + remaining + " lần thử."
            );
        }

        int updated = repository.markConsumedIfUnused(challenge.getId(), Instant.now());
        if (updated != 1) {
            throw new BadRequestException(
                    "LINK_CHALLENGE_USED",
                    "Yêu cầu liên kết tài khoản đã được sử dụng hoặc hết hạn. Vui lòng đăng nhập Google lại."
            );
        }

        // Chỉ đánh dấu email_verified khi Google đã xác minh email VÀ email khớp email chính của tài khoản
        boolean canMarkEmailVerified = challenge.isProviderEmailVerified()
                && targetUser.getEmail().equalsIgnoreCase(challenge.getProviderEmail());

        return userService.linkGoogleProvider(
                targetUser.getId(),
                challenge.getProviderUserId(),
                challenge.getProviderEmail(),
                challenge.getProviderAvatarUrl(),
                canMarkEmailVerified
        );
    }

    private AccountLinkChallenge loadActiveChallenge(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BadRequestException(
                    "LINK_CHALLENGE_INVALID",
                    "Yêu cầu liên kết tài khoản không hợp lệ."
            );
        }
        String hash = TokenHashUtils.sha256Hex(rawToken.trim());
        AccountLinkChallenge challenge = repository.findByTokenHash(hash)
                .orElseThrow(() -> new BadRequestException(
                        "LINK_CHALLENGE_INVALID",
                        "Yêu cầu liên kết tài khoản không tồn tại hoặc đã hết hạn."
                ));

        Instant now = Instant.now();
        if (challenge.isConsumed()) {
            throw new BadRequestException(
                    "LINK_CHALLENGE_USED",
                    "Yêu cầu liên kết tài khoản này đã được sử dụng. Vui lòng thử đăng nhập lại."
            );
        }
        if (challenge.isExpired(now)) {
            throw new BadRequestException(
                    "LINK_CHALLENGE_EXPIRED",
                    "Yêu cầu liên kết tài khoản đã hết hạn. Vui lòng đăng nhập lại bằng Google."
            );
        }
        if (challenge.getAttempts() >= challenge.getMaxAttempts()) {
            throw new BadRequestException(
                    "LINK_CHALLENGE_MAX_ATTEMPTS",
                    "Yêu cầu liên kết đã vượt quá số lần thử cho phép. Vui lòng thử lại từ đầu."
            );
        }
        return challenge;
    }
}
