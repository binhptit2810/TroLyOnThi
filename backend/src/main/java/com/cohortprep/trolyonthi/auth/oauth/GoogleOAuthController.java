package com.cohortprep.trolyonthi.auth.oauth;

import com.cohortprep.trolyonthi.auth.AuthRateLimiter;
import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.auth.oauth.dto.ConfirmAccountLinkRequest;
import com.cohortprep.trolyonthi.auth.oauth.dto.GoogleAuthResultResponse;
import com.cohortprep.trolyonthi.auth.oauth.dto.GoogleIdTokenLoginRequest;
import com.cohortprep.trolyonthi.auth.oauth.dto.LinkChallengeInfoResponse;
import com.cohortprep.trolyonthi.auth.oauth.dto.OAuthProvidersResponse;
import com.cohortprep.trolyonthi.users.UserProfileResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/oauth")
public class GoogleOAuthController {

    private final GoogleOAuthService googleOAuthService;
    private final AuthRateLimiter rateLimiter;

    public GoogleOAuthController(GoogleOAuthService googleOAuthService, AuthRateLimiter rateLimiter) {
        this.googleOAuthService = googleOAuthService;
        this.rateLimiter = rateLimiter;
    }

    @GetMapping("/providers")
    public OAuthProvidersResponse providers() {
        return googleOAuthService.getProvidersConfig();
    }

    @GetMapping("/google/authorize")
    public ResponseEntity<Void> authorizeGoogle(
            @RequestParam(name = "mode", defaultValue = "login") String mode,
            @RequestParam(name = "redirect", required = false) String redirect,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        rateLimiter.checkLimit(request, "oauth_google_authorize");
        URI targetUri = googleOAuthService.buildAuthorizationRedirect(mode, redirect, principal, response, null);
        return ResponseEntity.status(HttpStatus.FOUND).location(targetUri).build();
    }

    public record Registration(String policyVersion) {}
    public record Redirect(String url) {}

    @PostMapping("/google/register")
    public Redirect register(@RequestBody Registration body, HttpServletRequest request, HttpServletResponse response) {
        rateLimiter.checkLimit(request, "oauth_google_authorize");
        var accepted = com.cohortprep.trolyonthi.account.Acceptance.accept(body.policyVersion());
        return new Redirect(googleOAuthService.buildAuthorizationRedirect("login", "/overview", null, response, accepted).toString());
    }

    @GetMapping("/google/callback")
    public ResponseEntity<Void> googleCallback(
            @RequestParam(name = "code", required = false) String code,
            @RequestParam(name = "state", required = false) String state,
            @RequestParam(name = "error", required = false) String error,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        rateLimiter.checkLimit(request, "oauth_google_callback");
        URI redirectTarget = googleOAuthService.handleAuthorizationCallback(
                code,
                state,
                error,
                principal,
                request,
                response
        );
        return ResponseEntity.status(HttpStatus.FOUND).location(redirectTarget).build();
    }

    @PostMapping("/google/token")
    public GoogleAuthResultResponse authenticateWithGoogleIdToken(
            @Valid @RequestBody GoogleIdTokenLoginRequest body,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        rateLimiter.checkLimit(request, "oauth_google_token");
        return googleOAuthService.authenticateWithIdToken(body.idToken(), body.policyVersion(), request, response);
    }

    @GetMapping("/google/link-challenge/{token}")
    public LinkChallengeInfoResponse getLinkChallengeInfo(
            @PathVariable("token") String token,
            HttpServletRequest request
    ) {
        rateLimiter.checkLimit(request, "oauth_link_info");
        return googleOAuthService.getLinkChallengeInfo(token);
    }

    @PostMapping("/google/link/confirm")
    public UserProfileResponse confirmAccountLink(
            @Valid @RequestBody ConfirmAccountLinkRequest body,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        rateLimiter.checkLimit(request, "oauth_link_confirm");
        return googleOAuthService.confirmAccountLink(body, request, response);
    }
}
