package com.cohortprep.trolyonthi.account;

import com.cohortprep.trolyonthi.account.dto.AccountAuthMethodsResponse;
import com.cohortprep.trolyonthi.account.dto.LinkGoogleProviderRequest;
import com.cohortprep.trolyonthi.account.dto.SetPasswordRequest;
import com.cohortprep.trolyonthi.account.dto.UnlinkGoogleProviderRequest;
import com.cohortprep.trolyonthi.auth.AuthRateLimiter;
import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.auth.dto.OtpDispatchResponse;
import com.cohortprep.trolyonthi.users.UserProfileResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/account")
public class AccountSecurityController {

    private final AccountSecurityService accountSecurityService;
    private final AuthRateLimiter rateLimiter;

    private final com.cohortprep.trolyonthi.auth.AuthSessionService sessions;
    private final com.cohortprep.trolyonthi.users.UserService users;

    public AccountSecurityController(
            com.cohortprep.trolyonthi.auth.AuthSessionService sessions,
            com.cohortprep.trolyonthi.users.UserService users,
            AccountSecurityService accountSecurityService,
            AuthRateLimiter rateLimiter
    ) {
        this.sessions = sessions;
        this.users = users;
        this.accountSecurityService = accountSecurityService;
        this.rateLimiter = rateLimiter;
    }

    @GetMapping("/auth-methods")
    public AccountAuthMethodsResponse getAuthMethods(@AuthenticationPrincipal UserPrincipal principal) {
        return accountSecurityService.getAuthMethods(principal.getId());
    }

    @PostMapping("/reauth-otp")
    public OtpDispatchResponse sendReauthOtp(
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest request
    ) {
        rateLimiter.otp(request, principal.getEmail(), true);
        return accountSecurityService.sendSetPasswordReauthOtp(principal.getId());
    }

    @PostMapping("/password")
    public UserProfileResponse setOrChangePassword(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SetPasswordRequest body,
            jakarta.servlet.http.HttpServletResponse response,
            HttpServletRequest request
    ) {
        rateLimiter.checkLimit(request, "account_password");
        if (body.otp() != null) rateLimiter.otp(request, principal.getEmail(), false);
        var updated = accountSecurityService.setOrChangePassword(principal.getId(), body,
                principal.getSessionVersion(), request.getSession(false));
        sessions.establishSessionForUser(updated, request, response);
        return users.toUserProfile(updated);
    }

    @PostMapping("/providers/google/link")
    public AccountAuthMethodsResponse linkGoogleProvider(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody LinkGoogleProviderRequest body,
            HttpServletRequest request
    ) {
        rateLimiter.checkLimit(request, "account_link_google");
        return accountSecurityService.linkGoogleWithIdToken(principal.getId(), body);
    }

    @PostMapping("/providers/google/unlink")
    public AccountAuthMethodsResponse unlinkGoogleProviderPost(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody(required = false) UnlinkGoogleProviderRequest body,
            HttpServletRequest request
    ) {
        rateLimiter.checkLimit(request, "account_unlink_google");
        return accountSecurityService.unlinkGoogle(principal.getId(), body);
    }

    @DeleteMapping("/providers/google")
    public AccountAuthMethodsResponse unlinkGoogleProviderDelete(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody(required = false) UnlinkGoogleProviderRequest body,
            HttpServletRequest request
    ) {
        rateLimiter.checkLimit(request, "account_unlink_google");
        return accountSecurityService.unlinkGoogle(principal.getId(), body);
    }
}
