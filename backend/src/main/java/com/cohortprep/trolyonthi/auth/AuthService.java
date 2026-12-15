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
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final CookieCsrfTokenRepository csrfTokenRepository;
    private final EmailOtpService emailOtpService;
    private final EmailVerificationProperties emailVerificationProperties;
    private final String sessionCookieName;
    private final boolean cookieSecure;

    public AuthService(
            UserService userService,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            CookieCsrfTokenRepository csrfTokenRepository,
            EmailOtpService emailOtpService,
            EmailVerificationProperties emailVerificationProperties,
            @Value("${server.servlet.session.cookie.name:COHORTPREP_SESSION}") String sessionCookieName,
            @Value("${server.servlet.session.cookie.secure:false}") boolean cookieSecure
    ) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
        this.emailOtpService = emailOtpService;
        this.emailVerificationProperties = emailVerificationProperties;
        this.sessionCookieName = sessionCookieName;
        this.cookieSecure = cookieSecure;
    }

    @Transactional
    public UserProfileResponse register(RegisterRequest request) {
        String encodedPassword = passwordEncoder.encode(request.password());
        boolean autoVerified = !emailVerificationProperties.isRequired();
        User createdUser = userService.createUser(
                request.email(),
                request.displayName(),
                encodedPassword,
                UserRole.STUDENT,
                autoVerified
        );
        if (!autoVerified) {
            emailOtpService.issueOtp(createdUser, OtpPurpose.VERIFY_EMAIL, false);
        }
        return UserProfileResponse.from(createdUser);
    }

    public UserProfileResponse login(
            LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        return authenticateForRole(request, UserRole.STUDENT, httpRequest, httpResponse);
    }

    public UserProfileResponse loginAdmin(
            LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        return authenticateForRole(request, UserRole.ADMIN, httpRequest, httpResponse);
    }

    private UserProfileResponse authenticateForRole(
            LoginRequest request,
            UserRole requiredRole,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String normalizedEmail = UserService.normalizeEmail(request.email());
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

        establishSession(authentication, httpRequest, httpResponse);
        return UserProfileResponse.from(user);
    }

    public UserProfileResponse verifyEmail(
            VerifyEmailRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        Long userId = emailOtpService.verifyAndConsumeOtp(
                request.email(),
                OtpPurpose.VERIFY_EMAIL,
                request.otp()
        );
        User existing = userService.getById(userId);
        if (existing.getStatus() != UserStatus.ACTIVE) {
            throw new DisabledException("Account is disabled");
        }
        User verifiedUser = userService.markEmailVerified(userId);

        UserPrincipal principal = new UserPrincipal(verifiedUser);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal,
                null,
                principal.getAuthorities()
        );
        establishSession(authentication, httpRequest, httpResponse);

        return UserProfileResponse.from(verifiedUser);
    }

    public OtpDispatchResponse resendVerificationOtp(ResendOtpRequest request) {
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
            return emailOtpService.issueOtp(optionalUser.get(), OtpPurpose.RESET_PASSWORD, true);
        }
        return new OtpDispatchResponse(
                "Nếu email tồn tại trong hệ thống, mã OTP đặt lại mật khẩu đã được gửi tới hộp thư của bạn.",
                emailOtpService.getResendCooldownSeconds(),
                emailOtpService.getOtpExpirySeconds()
        );
    }

    public MessageResponse resetPassword(ResetPasswordRequest request) {
        Long userId = emailOtpService.verifyAndConsumeOtp(
                request.email(),
                OtpPurpose.RESET_PASSWORD,
                request.otp()
        );
        User existing = userService.getById(userId);
        if (existing.getStatus() != UserStatus.ACTIVE) {
            throw new DisabledException("Account is disabled");
        }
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

        rotateCsrfToken(httpRequest, httpResponse);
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
        return UserProfileResponse.from(user);
    }

    private void establishSession(
            Authentication authentication,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        if (httpRequest.getSession(false) != null) {
            httpRequest.changeSessionId();
        } else {
            httpRequest.getSession(true);
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        rotateCsrfToken(httpRequest, httpResponse);
    }

    private void rotateCsrfToken(HttpServletRequest request, HttpServletResponse response) {
        CsrfToken newToken = csrfTokenRepository.generateToken(request);
        csrfTokenRepository.saveToken(newToken, request, response);
    }
}
