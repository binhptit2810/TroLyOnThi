package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.auth.dto.ForgotPasswordRequest;
import com.cohortprep.trolyonthi.auth.dto.LoginRequest;
import com.cohortprep.trolyonthi.auth.dto.MessageResponse;
import com.cohortprep.trolyonthi.auth.dto.OtpDispatchResponse;
import com.cohortprep.trolyonthi.auth.dto.RegisterRequest;
import com.cohortprep.trolyonthi.auth.dto.ResendOtpRequest;
import com.cohortprep.trolyonthi.auth.dto.ResetPasswordRequest;
import com.cohortprep.trolyonthi.auth.dto.VerifyEmailRequest;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.UnauthorizedException;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserProfileResponse;
import com.cohortprep.trolyonthi.users.UserRole;
import com.cohortprep.trolyonthi.users.UserService;
import com.cohortprep.trolyonthi.users.UserStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final AuthSessionService sessionService;
    private final EmailOtpService emailOtpService;
    private final PendingRegistrationService pendingRegistrationService;
    private final EmailVerificationProperties emailVerificationProperties;
    private final String sessionCookieName;
    private final boolean cookieSecure;

    private final AdminFactor factor;
    private final AdminPasskeys passkeys;

    public AuthService(
            AdminFactor factor, AdminPasskeys passkeys,
            UserService userService,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            AuthSessionService sessionService,
            EmailOtpService emailOtpService,
            PendingRegistrationService pendingRegistrationService,
            EmailVerificationProperties emailVerificationProperties,
            @Value("${server.servlet.session.cookie.name:COHORTPREP_SESSION}") String sessionCookieName,
            @Value("${server.servlet.session.cookie.secure:false}") boolean cookieSecure
    ) {
        this.factor = factor;
        this.passkeys = passkeys;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.sessionService = sessionService;
        this.emailOtpService = emailOtpService;
        this.pendingRegistrationService = pendingRegistrationService;
        this.emailVerificationProperties = emailVerificationProperties;
        this.sessionCookieName = sessionCookieName;
        this.cookieSecure = cookieSecure;
    }

    @Transactional
    public UserProfileResponse register(RegisterRequest request) {
        var accepted = com.cohortprep.trolyonthi.account.Acceptance.accept(request.policyVersion());
        userService.ensureEmailAvailableForRegistration(request.email());
        String encodedPassword = passwordEncoder.encode(request.password());

        if (emailVerificationProperties.isRequired()) {
            // Chỉ lưu tạm vào pending_registrations và gửi OTP; KHÔNG tạo dòng trong users cho đến khi xác thực OTP
            PendingRegistration pending = pendingRegistrationService.startOrRefresh(
                    request.email(),
                    request.displayName(),
                    encodedPassword, accepted
            );
            return UserProfileResponse.pendingRegistration(pending.getEmail(), pending.getDisplayName());
        }

        User createdUser = userService.createUser(
                request.email(),
                request.displayName(),
                encodedPassword,
                UserRole.STUDENT,
                true
        );
        createdUser.accept(accepted);
        return userService.toUserProfile(createdUser);
    }

    public UserProfileResponse login(
            LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        var user = authenticateForRole(request, UserRole.STUDENT);
        sessionService.establishSessionForUser(user, httpRequest, httpResponse);
        return userService.toUserProfile(user);
    }

    public AdminFactor.Setup adminChallenge(LoginRequest request, HttpServletRequest httpRequest) {
        var user = authenticateForRole(request, UserRole.ADMIN);
        var principal = new UserPrincipal(user);
        var setup = factor.begin(principal, httpRequest);
        if (setup.setupKey() != null) return setup;
        return new AdminFactor.Setup(null, setup.backupCodes(), passkeys.beginLogin(principal, httpRequest));
    }

    public UserProfileResponse loginAdmin(
            LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        var user = authenticateForRole(request, UserRole.ADMIN);
        var principal = new UserPrincipal(user);
        if (request.passkey() == null) factor.verify(principal, request.code(), httpRequest);
        else passkeys.verify(principal, request.passkey(), httpRequest);
        sessionService.establishSessionForUser(user, httpRequest, httpResponse);
        return userService.toUserProfile(user);
    }

    private User authenticateForRole(LoginRequest request, UserRole requiredRole) {
        String normalizedEmail = UserService.normalizeEmail(request.email());

        // Kiểm tra trước tài khoản chỉ dùng Google (password_hash = null) để tránh BCrypt warning và báo lỗi đồng nhất
        Optional<User> preLookup = userService.findByEmail(normalizedEmail);
        if (preLookup.isPresent() && !preLookup.get().hasPassword()) {
            User existing = preLookup.get();
            if (existing.getStatus() != UserStatus.ACTIVE) {
                throw new DisabledException("Account is disabled");
            }
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Email hoặc mật khẩu không chính xác.");
        }

        // Nếu người dùng mới đăng ký chờ OTP (chưa có trong users) và nhập đúng mật khẩu, hướng dẫn sang bước nhập OTP
        if (preLookup.isEmpty() && requiredRole == UserRole.STUDENT && emailVerificationProperties.isRequired()) {
            Optional<PendingRegistration> pendingOpt = pendingRegistrationService.findByEmail(normalizedEmail);
            if (pendingOpt.isPresent()) {
                if (passwordEncoder.matches(request.password(), pendingOpt.get().getPasswordHash())) {
                    throw new ForbiddenException(
                            "EMAIL_NOT_VERIFIED",
                            "Email chưa được xác thực OTP. Vui lòng nhập mã OTP đã gửi tới email của bạn để hoàn tất tạo tài khoản."
                    );
                }
                throw new UnauthorizedException("INVALID_CREDENTIALS", "Email hoặc mật khẩu không chính xác.");
            }
        }

        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(normalizedEmail, request.password())
        );

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        User user = userService.getById(principal.getId());
        if (user.getRole() != requiredRole) {
            // Trả lỗi đồng nhất 401 để không lộ sự tồn tại của tài khoản admin hay cổng /admin
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Email hoặc mật khẩu không chính xác.");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new DisabledException("Account is disabled");
        }
        if (requiredRole == UserRole.STUDENT && emailVerificationProperties.isRequired() && !user.isEmailVerified()) {
            throw new ForbiddenException(
                    "EMAIL_NOT_VERIFIED",
                    "Tài khoản chưa xác thực email. Vui lòng nhập mã OTP đã gửi tới email của bạn để kích hoạt."
            );
        }

        if (principal.getSessionVersion() != user.getSessionVersion()) {
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Vui lòng đăng nhập lại.");
        }
        return user;
    }

    public UserProfileResponse verifyEmail(
            VerifyEmailRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        // Ưu tiên hoàn tất đăng ký chờ (pending_registrations -> tạo users chính thức sau khi OTP hợp lệ)
        Optional<User> finalizedPendingUser = pendingRegistrationService.verifyAndFinalizeIfPending(
                request.email(),
                request.otp()
        );
        if (finalizedPendingUser.isPresent()) {
            User verifiedUser = finalizedPendingUser.get();
            sessionService.establishSessionForUser(verifiedUser, httpRequest, httpResponse);
            return userService.toUserProfile(verifiedUser);
        }

        // Tương thích ngược với tài khoản cũ đang ở trạng thái email_verified = false trong bảng users
        Long userId = emailOtpService.verifyAndConsumeOtp(
                request.email(),
                OtpPurpose.VERIFY_EMAIL,
                request.otp()
        );
        User existing = userService.getById(userId);
        if (existing.getStatus() != UserStatus.ACTIVE) {
            throw new DisabledException("Account is disabled");
        }
        if (existing.getRole() != UserRole.STUDENT) {
            throw new ForbiddenException("VERIFICATION_NOT_ALLOWED", "Không thể xác minh tài khoản.");
        }
        User verifiedUser = userService.markEmailVerified(userId);
        sessionService.establishSessionForUser(verifiedUser, httpRequest, httpResponse);
        return userService.toUserProfile(verifiedUser);
    }

    public OtpDispatchResponse resendVerificationOtp(ResendOtpRequest request) {
        Optional<OtpDispatchResponse> pendingResent = pendingRegistrationService.resendOtpIfPending(request.email());
        if (pendingResent.isPresent()) {
            return pendingResent.get();
        }

        Optional<User> optionalUser = userService.findByEmail(request.email());
        if (optionalUser.isEmpty()) {
            return new OtpDispatchResponse(
                    "Nếu email tồn tại và chưa xác thực, mã OTP mới đã được gửi tới hộp thư của bạn.",
                    emailOtpService.getResendCooldownSeconds(),
                    emailOtpService.getOtpExpirySeconds()
            );
        }
        User user = optionalUser.get();
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new DisabledException("Account is disabled");
        }
        if (user.isEmailVerified()) {
            throw new BadRequestException(
                    "EMAIL_ALREADY_VERIFIED",
                    "Email này đã được xác thực trước đó. Bạn có thể đăng nhập ngay."
            );
        }
        return emailOtpService.issueOtp(user, OtpPurpose.VERIFY_EMAIL, true);
    }

    public OtpDispatchResponse requestPasswordReset(ForgotPasswordRequest request) {
        Optional<User> optionalUser = userService.findByEmail(request.email());
        if (optionalUser.isPresent()
                && optionalUser.get().getRole() == UserRole.STUDENT
                && optionalUser.get().getStatus() == UserStatus.ACTIVE) {
            try {
                emailOtpService.issueOtp(optionalUser.get(), OtpPurpose.RESET_PASSWORD, true);
            } catch (com.cohortprep.trolyonthi.common.TooManyRequestsException |
                     com.cohortprep.trolyonthi.common.EmailDeliveryException ignored) {
                // Do not reveal account-dependent cooldown or delivery status.
            }
        }
        return new OtpDispatchResponse(
                "Nếu email tồn tại trong hệ thống, mã OTP đặt lại mật khẩu đã được gửi tới hộp thư của bạn.",
                emailOtpService.getResendCooldownSeconds(),
                emailOtpService.getOtpExpirySeconds()
        );
    }

    private com.cohortprep.trolyonthi.common.BadRequestException invalidReset() {
        return new com.cohortprep.trolyonthi.common.BadRequestException("OTP_INVALID", "Mã không hợp lệ hoặc đã hết hạn.");
    }

    public MessageResponse resetPassword(ResetPasswordRequest request) {
        Long userId;
        try {
            userId = emailOtpService.verifyAndConsumeOtp(request.email(), OtpPurpose.RESET_PASSWORD, request.otp());
        } catch (com.cohortprep.trolyonthi.common.BadRequestException invalid) {
            throw invalidReset();
        }
        User existing = userService.getById(userId);
        if (existing.getStatus() != UserStatus.ACTIVE || existing.getRole() != UserRole.STUDENT) throw invalidReset();
        String encodedPassword = passwordEncoder.encode(request.newPassword());
        userService.resetPasswordAndVerify(userId, encodedPassword);
        return new MessageResponse("Đặt lại mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới.");
    }

    public void logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse, Authentication authentication) {
        new SecurityContextLogoutHandler().logout(httpRequest, httpResponse, authentication);

        ResponseCookie clearedSessionCookie = ResponseCookie.from(sessionCookieName, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/")
                .maxAge(0)
                .build();
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, clearedSessionCookie.toString());

        sessionService.rotateCsrfToken(httpRequest, httpResponse);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUser(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("UNAUTHORIZED", "Phiên đăng nhập chưa hợp lệ.");
        }
        User user = userService.getById(principal.getId());
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new DisabledException("Account is disabled");
        }
        return userService.toUserProfile(user);
    }
}
