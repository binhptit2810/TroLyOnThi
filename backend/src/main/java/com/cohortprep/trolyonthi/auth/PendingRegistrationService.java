package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.auth.dto.OtpDispatchResponse;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.TooManyRequestsException;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserRole;
import com.cohortprep.trolyonthi.users.UserService;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PendingRegistrationService {

    private final PendingRegistrationRepository repository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final EmailSender emailSender;
    private final EmailVerificationProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public PendingRegistrationService(
            PendingRegistrationRepository repository,
            UserService userService,
            PasswordEncoder passwordEncoder,
            EmailSender emailSender,
            EmailVerificationProperties properties
    ) {
        this.repository = repository;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.emailSender = emailSender;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public Optional<PendingRegistration> findByEmail(String rawEmail) {
        return repository.findByEmail(UserService.normalizeEmail(rawEmail));
    }

    @Transactional(readOnly = true)
    public boolean existsForEmail(String rawEmail) {
        return repository.existsByEmail(UserService.normalizeEmail(rawEmail));
    }

    @Transactional
    public PendingRegistration startOrRefresh(String rawEmail, String rawDisplayName, String encodedPassword,
                                              com.cohortprep.trolyonthi.account.Acceptance accepted) {
        String normalizedEmail = UserService.normalizeEmail(rawEmail);
        String trimmedDisplayName = rawDisplayName.trim();
        Instant now = Instant.now();

        // Dọn dẹp các đăng ký chờ đã hết hạn quá 1 giờ để bảng luôn gọn
        repository.deleteByExpiresAtBefore(now.minusSeconds(3600));

        Optional<PendingRegistration> existingOpt = repository.findLockedByEmail(normalizedEmail);
        if (existingOpt.isPresent()) {
            enforceCooldown(existingOpt.get(), now);
        }

        String rawOtp = generateNumericOtp();
        String hashedOtp = passwordEncoder.encode(rawOtp);
        Instant expiresAt = now.plusSeconds(properties.getOtpExpiryMinutes() * 60L);

        PendingRegistration pending;
        if (existingOpt.isPresent()) {
            pending = existingOpt.get();
            pending.refreshRegistration(
                    trimmedDisplayName,
                    encodedPassword,
                    hashedOtp,
                    properties.getMaxAttempts(),
                    expiresAt,
                    now
            );
        } else {
            pending = new PendingRegistration(
                    normalizedEmail,
                    trimmedDisplayName,
                    encodedPassword,
                    hashedOtp,
                    properties.getMaxAttempts(),
                    expiresAt,
                    now
            );
        }
        pending.accept(accepted);
        PendingRegistration saved = repository.saveAndFlush(pending);

        emailSender.sendOtpEmail(
                normalizedEmail,
                trimmedDisplayName,
                rawOtp,
                OtpPurpose.VERIFY_EMAIL,
                properties.getOtpExpiryMinutes()
        );
        return saved;
    }

    @Transactional
    public Optional<OtpDispatchResponse> resendOtpIfPending(String rawEmail) {
        String normalizedEmail = UserService.normalizeEmail(rawEmail);
        Optional<PendingRegistration> pendingOpt = repository.findLockedByEmail(normalizedEmail);
        if (pendingOpt.isEmpty()) {
            return Optional.empty();
        }

        Instant now = Instant.now();
        PendingRegistration pending = pendingOpt.get();
        enforceCooldown(pending, now);

        String rawOtp = generateNumericOtp();
        String hashedOtp = passwordEncoder.encode(rawOtp);
        Instant expiresAt = now.plusSeconds(properties.getOtpExpiryMinutes() * 60L);

        pending.refreshOtp(hashedOtp, properties.getMaxAttempts(), expiresAt, now);
        repository.saveAndFlush(pending);

        emailSender.sendOtpEmail(
                normalizedEmail,
                pending.getDisplayName(),
                rawOtp,
                OtpPurpose.VERIFY_EMAIL,
                properties.getOtpExpiryMinutes()
        );

        return Optional.of(new OtpDispatchResponse(
                "Đã gửi mã OTP 6 chữ số tới email của bạn. Mã có hiệu lực trong "
                        + properties.getOtpExpiryMinutes() + " phút.",
                properties.getResendCooldownSeconds(),
                properties.getOtpExpiryMinutes() * 60
        ));
    }

    /**
     * Xác thực mã OTP của đăng ký chờ. Chỉ tạo bản ghi chính thức trong bảng `users` (email_verified = true)
     * và xóa bản ghi tạm khi OTP khớp hoàn toàn. Khi nhập sai mã, tăng số lần thử và không rollback.
     */
    @Transactional(noRollbackFor = BadRequestException.class)
    public Optional<User> verifyAndFinalizeIfPending(String rawEmail, String rawOtp) {
        String normalizedEmail = UserService.normalizeEmail(rawEmail);
        Optional<PendingRegistration> pendingOpt = repository.findLockedByEmail(normalizedEmail);
        if (pendingOpt.isEmpty()) {
            return Optional.empty();
        }

        PendingRegistration pending = pendingOpt.get();
        String trimmedOtp = rawOtp == null ? "" : rawOtp.trim();
        Instant now = Instant.now();

        if (pending.isExpired(now)) {
            throw new BadRequestException(
                    "OTP_EXPIRED",
                    "Mã xác thực đã hết hạn. Vui lòng bấm gửi lại mã OTP mới."
            );
        }

        if (pending.getAttempts() >= pending.getMaxAttempts()) {
            throw new BadRequestException(
                    "OTP_MAX_ATTEMPTS",
                    "Bạn đã nhập sai mã quá số lần cho phép. Vui lòng yêu cầu mã OTP mới."
            );
        }

        if (!passwordEncoder.matches(trimmedOtp, pending.getOtpHash())) {
            pending.incrementAttempts();
            repository.saveAndFlush(pending);
            int remaining = Math.max(0, pending.getMaxAttempts() - pending.getAttempts());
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

        if (pending.acceptance() == null) throw com.cohortprep.trolyonthi.account.Acceptance.missing();
        User createdUser = userService.createUser(
                pending.getEmail(),
                pending.getDisplayName(),
                pending.getPasswordHash(),
                UserRole.STUDENT,
                true
        );
        createdUser.accept(pending.acceptance().requireCurrent());
        repository.delete(pending);
        repository.flush();
        return Optional.of(createdUser);
    }

    @Transactional
    public void deleteIfExists(String rawEmail) {
        String normalizedEmail = UserService.normalizeEmail(rawEmail);
        if (!normalizedEmail.isBlank()) {
            repository.deleteByEmail(normalizedEmail);
        }
    }

    private void enforceCooldown(PendingRegistration pending, Instant now) {
        if (properties.getResendCooldownSeconds() <= 0) {
            return;
        }
        Instant nextAllowedAt = pending.getLastSentAt().plusSeconds(properties.getResendCooldownSeconds());
        if (nextAllowedAt.isAfter(now)) {
            long waitSeconds = Math.max(1L, Duration.between(now, nextAllowedAt).toSeconds() + 1L);
            throw new TooManyRequestsException(
                    "OTP_RESEND_COOLDOWN",
                    "Vui lòng đợi " + waitSeconds + " giây trước khi yêu cầu gửi lại mã OTP."
            );
        }
    }

    private String generateNumericOtp() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }
}
