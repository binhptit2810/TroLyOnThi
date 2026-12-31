package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.auth.dto.OtpDispatchResponse;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.TooManyRequestsException;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserService;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailOtpService {

    private final EmailOtpTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailSender emailSender;
    private final EmailVerificationProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public EmailOtpService(
            EmailOtpTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            EmailSender emailSender,
            EmailVerificationProperties properties
    ) {
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailSender = emailSender;
        this.properties = properties;
    }

    @Transactional
    public OtpDispatchResponse issueOtp(User user, OtpPurpose purpose, boolean enforceCooldown) {
        Instant now = Instant.now();
        String normalizedEmail = user.getEmail();

        if (enforceCooldown && properties.getResendCooldownSeconds() > 0) {
            tokenRepository.findTopByEmailAndPurposeOrderByCreatedAtDescIdDesc(normalizedEmail, purpose)
                    .ifPresent(latest -> {
                        Instant nextAllowedAt = latest.getCreatedAt()
                                .plusSeconds(properties.getResendCooldownSeconds());
                        if (nextAllowedAt.isAfter(now)) {
                            long waitSeconds = Math.max(1L, Duration.between(now, nextAllowedAt).toSeconds() + 1L);
                            throw new TooManyRequestsException(
                                    "OTP_RESEND_COOLDOWN",
                                    "Vui lòng đợi " + waitSeconds + " giây trước khi yêu cầu gửi lại mã OTP."
                            );
                        }
                    });
        }

        // Vô hiệu hóa các mã OTP cũ chưa dùng của cùng mục đích
        List<EmailOtpToken> activeTokens = tokenRepository.findByEmailAndPurposeAndConsumedAtIsNull(
                normalizedEmail,
                purpose
        );
        for (EmailOtpToken oldToken : activeTokens) {
            oldToken.markConsumed(now);
        }
        if (!activeTokens.isEmpty()) {
            tokenRepository.saveAllAndFlush(activeTokens);
        }

        String rawOtp = generateNumericOtp();
        String hashedOtp = passwordEncoder.encode(rawOtp);
        Instant expiresAt = now.plusSeconds(properties.getOtpExpiryMinutes() * 60L);

        EmailOtpToken token = new EmailOtpToken(
                user,
                normalizedEmail,
                purpose,
                hashedOtp,
                properties.getMaxAttempts(),
                expiresAt,
                now
        );
        tokenRepository.saveAndFlush(token);

        emailSender.sendOtpEmail(
                normalizedEmail,
                user.getDisplayName(),
                rawOtp,
                purpose,
                properties.getOtpExpiryMinutes()
        );

        String message = switch (purpose) {
            case VERIFY_EMAIL -> "Đã gửi mã OTP 6 chữ số tới email của bạn. Mã có hiệu lực trong "
                    + properties.getOtpExpiryMinutes() + " phút.";
            case DELETE_ACCOUNT -> "Đã gửi mã xác nhận xóa tài khoản tới email của bạn.";
            case SET_PASSWORD -> "Đã gửi mã OTP 6 chữ số xác nhận thiết lập mật khẩu tới email của bạn. Mã có hiệu lực trong "
                    + properties.getOtpExpiryMinutes() + " phút.";
            case RESET_PASSWORD -> "Nếu email tồn tại trong hệ thống, mã OTP đặt lại mật khẩu đã được gửi tới hộp thư của bạn.";
        };

        return new OtpDispatchResponse(
                message,
                properties.getResendCooldownSeconds(),
                properties.getOtpExpiryMinutes() * 60
        );
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public Long verifyAndConsumeOtp(String rawEmail, OtpPurpose purpose, String rawOtp) {
        String normalizedEmail = UserService.normalizeEmail(rawEmail);
        String trimmedOtp = rawOtp == null ? "" : rawOtp.trim();
        Instant now = Instant.now();

        EmailOtpToken token = tokenRepository
                .findTopByEmailAndPurposeOrderByCreatedAtDescIdDesc(normalizedEmail, purpose)
                .orElseThrow(() -> new BadRequestException(
                        "OTP_INVALID",
                        "Mã xác thực không hợp lệ hoặc chưa được tạo. Vui lòng yêu cầu mã OTP mới."
                ));

        if (token.isConsumed()) {
            throw new BadRequestException(
                    "OTP_INVALID",
                    "Mã xác thực đã được sử dụng hoặc thay thế. Vui lòng yêu cầu mã OTP mới."
            );
        }

        if (token.isExpired(now)) {
            token.markConsumed(now);
            tokenRepository.saveAndFlush(token);
            throw new BadRequestException(
                    "OTP_EXPIRED",
                    "Mã xác thực đã hết hạn. Vui lòng bấm gửi lại mã OTP mới."
            );
        }

        if (token.getAttempts() >= token.getMaxAttempts()) {
            throw new BadRequestException(
                    "OTP_MAX_ATTEMPTS",
                    "Bạn đã nhập sai mã quá số lần cho phép. Vui lòng yêu cầu mã OTP mới."
            );
        }

        if (!passwordEncoder.matches(trimmedOtp, token.getCodeHash())) {
            token.incrementAttempts();
            tokenRepository.saveAndFlush(token);
            int remaining = Math.max(0, token.getMaxAttempts() - token.getAttempts());
            if (remaining == 0) {
                throw new BadRequestException(
                        "OTP_MAX_ATTEMPTS",
                        "Mã xác thực không chính xác và đã hết số lần thử. Vui lòng gửi lại mã OTP mới."
                );
            }
            throw new BadRequestException(
                    "OTP_INVALID",
                    "Mã xác thực không chính xác. Bạn còn " + remaining + " lần thử."
            );
        }

        token.markConsumed(now);
        tokenRepository.saveAndFlush(token);
        return token.getUser().getId();
    }

    public int getResendCooldownSeconds() {
        return properties.getResendCooldownSeconds();
    }

    public int getOtpExpirySeconds() {
        return properties.getOtpExpiryMinutes() * 60;
    }

    private String generateNumericOtp() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }
}
