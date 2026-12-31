package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.auth.dto.CsrfTokenResponse;
import com.cohortprep.trolyonthi.auth.dto.ForgotPasswordRequest;
import com.cohortprep.trolyonthi.auth.dto.LoginRequest;
import com.cohortprep.trolyonthi.auth.dto.MessageResponse;
import com.cohortprep.trolyonthi.auth.dto.OtpDispatchResponse;
import com.cohortprep.trolyonthi.auth.dto.RegisterRequest;
import com.cohortprep.trolyonthi.auth.dto.ResendOtpRequest;
import com.cohortprep.trolyonthi.auth.dto.ResetPasswordRequest;
import com.cohortprep.trolyonthi.auth.dto.VerifyEmailRequest;
import com.cohortprep.trolyonthi.users.UserProfileResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final CookieCsrfTokenRepository csrfTokenRepository;
    private final AuthRateLimiter rateLimiter;

    public AuthController(
            AuthService authService,
            CookieCsrfTokenRepository csrfTokenRepository,
            AuthRateLimiter rateLimiter
    ) {
        this.authService = authService;
        this.csrfTokenRepository = csrfTokenRepository;
        this.rateLimiter = rateLimiter;
    }

    @GetMapping("/csrf")
    public CsrfTokenResponse csrf(HttpServletRequest request, HttpServletResponse response) {
        CsrfToken token = (CsrfToken) request.getAttribute(SpaCsrfTokenRequestHandler.RAW_CSRF_TOKEN_ATTRIBUTE);
        if (token == null) {
            token = csrfTokenRepository.loadToken(request);
        }
        if (token == null) {
            token = csrfTokenRepository.generateToken(request);
            csrfTokenRepository.saveToken(token, request, response);
        }
        return new CsrfTokenResponse(
                token.getHeaderName(),
                token.getParameterName(),
                token.getToken()
        );
    }

    @PostMapping("/register")
    public ResponseEntity<UserProfileResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimiter.checkLimit(httpRequest, "auth_register");
        rateLimiter.otp(httpRequest, request.email(), true);
        UserProfileResponse profile = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(profile);
    }

    @PostMapping("/login")
    public UserProfileResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        rateLimiter.checkLimit(httpRequest, "auth_login");
        return authService.login(request, httpRequest, httpResponse);
    }

    @PostMapping("/admin/challenge")
    public AdminFactor.Setup challenge(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        rateLimiter.checkLimit(httpRequest, "auth_admin_login");
        return authService.adminChallenge(request, httpRequest);
    }

    @PostMapping("/admin/login")
    public UserProfileResponse loginAdmin(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        rateLimiter.checkLimit(httpRequest, "auth_admin_login");
        if (request.code() != null || request.passkey() != null) rateLimiter.adminFactor(httpRequest, request.email());
        return authService.loginAdmin(request, httpRequest, httpResponse);
    }

    @PostMapping("/verify-email")
    public UserProfileResponse verifyEmail(
            @Valid @RequestBody VerifyEmailRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        rateLimiter.checkLimit(httpRequest, "auth_verify_email");
        rateLimiter.otp(httpRequest, request.email(), false);
        return authService.verifyEmail(request, httpRequest, httpResponse);
    }

    @PostMapping("/resend-otp")
    public OtpDispatchResponse resendOtp(
            @Valid @RequestBody ResendOtpRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimiter.checkLimit(httpRequest, "auth_resend_otp");
        rateLimiter.otp(httpRequest, request.email(), true);
        return authService.resendVerificationOtp(request);
    }

    @PostMapping("/forgot-password")
    public OtpDispatchResponse forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimiter.checkLimit(httpRequest, "auth_forgot_password");
        rateLimiter.otp(httpRequest, request.email(), true);
        return authService.requestPasswordReset(request);
    }

    @PostMapping("/reset-password")
    public MessageResponse resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        rateLimiter.checkLimit(httpRequest, "auth_reset_password");
        rateLimiter.otp(httpRequest, request.email(), false);
        return authService.resetPassword(request);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse,
            Authentication authentication
    ) {
        authService.logout(httpRequest, httpResponse, authentication);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UserProfileResponse me(@AuthenticationPrincipal UserPrincipal principal) {
        return authService.getCurrentUser(principal);
    }
}
