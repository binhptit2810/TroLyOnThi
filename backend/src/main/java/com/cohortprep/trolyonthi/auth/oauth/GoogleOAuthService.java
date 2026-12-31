package com.cohortprep.trolyonthi.auth.oauth;

import com.cohortprep.trolyonthi.auth.AuthSessionService;
import com.cohortprep.trolyonthi.auth.PendingRegistrationService;
import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.auth.oauth.dto.ConfirmAccountLinkRequest;
import com.cohortprep.trolyonthi.auth.oauth.dto.GoogleAuthResultResponse;
import com.cohortprep.trolyonthi.auth.oauth.dto.LinkChallengeInfoResponse;
import com.cohortprep.trolyonthi.auth.oauth.dto.OAuthProvidersResponse;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ConflictException;
import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.UnauthorizedException;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserProfileResponse;
import com.cohortprep.trolyonthi.users.UserRole;
import com.cohortprep.trolyonthi.account.Acceptance;
import com.cohortprep.trolyonthi.users.UserService;
import com.cohortprep.trolyonthi.users.UserStatus;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class GoogleOAuthService {

    private static final Logger log = LoggerFactory.getLogger(GoogleOAuthService.class);
    private static final String OAUTH_STATE_COOKIE = "COHORTPREP_OAUTH_STATE";
    private static final Set<String> ALLOWED_RETURN_PREFIXES = Set.of(
            "/overview",
            "/courses",
            "/study-together",
            "/account"
    );

    private final GoogleOAuthProperties properties;
    private final OAuthStateService stateService;
    private final GoogleTokenExchanger tokenExchanger;
    private final GoogleIdTokenVerifier idTokenVerifier;
    private final AccountLinkChallengeService linkChallengeService;
    private final UserService userService;
    private final AuthSessionService sessionService;
    private final PendingRegistrationService pendingRegistrationService;
    private final boolean cookieSecure;

    public GoogleOAuthService(
            GoogleOAuthProperties properties,
            OAuthStateService stateService,
            GoogleTokenExchanger tokenExchanger,
            GoogleIdTokenVerifier idTokenVerifier,
            AccountLinkChallengeService linkChallengeService,
            UserService userService,
            AuthSessionService sessionService,
            PendingRegistrationService pendingRegistrationService,
            @Value("${server.servlet.session.cookie.secure:false}") boolean cookieSecure
    ) {
        this.properties = properties;
        this.stateService = stateService;
        this.tokenExchanger = tokenExchanger;
        this.idTokenVerifier = idTokenVerifier;
        this.linkChallengeService = linkChallengeService;
        this.userService = userService;
        this.sessionService = sessionService;
        this.pendingRegistrationService = pendingRegistrationService;
        this.cookieSecure = cookieSecure;
    }

    public OAuthProvidersResponse getProvidersConfig() {
        boolean enabled = properties.isAuthorizationCodeConfigured();
        return new OAuthProvidersResponse(
                enabled,
                "/api/v1/auth/oauth/google/authorize?mode=login",
                "/api/v1/auth/oauth/google/authorize?mode=link"
        );
    }

    public URI buildAuthorizationRedirect(
            String modeRaw,
            String requestedReturnPath,
            UserPrincipal currentPrincipal,
            HttpServletResponse response,
            Acceptance accepted
    ) {
        OAuthMode mode = "link".equalsIgnoreCase(modeRaw) ? OAuthMode.LINK : OAuthMode.LOGIN;
        String fallbackPath = mode == OAuthMode.LINK ? "/account" : "/login";

        if (!properties.isAuthorizationCodeConfigured()) {
            return buildFrontendErrorRedirect(fallbackPath, "GOOGLE_NOT_CONFIGURED");
        }

        Long initiatingUserId = null;
        if (mode == OAuthMode.LINK) {
            if (currentPrincipal == null) {
                return buildFrontendErrorRedirect("/login", "AUTH_REQUIRED_FOR_LINK");
            }
            User currentUser = userService.getById(currentPrincipal.getId());
            if (currentUser.getStatus() != UserStatus.ACTIVE) {
                return buildFrontendErrorRedirect("/login", "ACCOUNT_DISABLED");
            }
            if (currentUser.getRole() != UserRole.STUDENT) {
                return buildFrontendErrorRedirect("/account", "OAUTH_ROLE_NOT_ALLOWED");
            }
            initiatingUserId = currentUser.getId();
        }

        String safeReturnPath = sanitizeReturnPath(
                requestedReturnPath,
                mode == OAuthMode.LINK ? "/account" : "/overview"
        );

        OAuthStateService.CreatedState state = stateService.createState(mode, initiatingUserId, safeReturnPath, accepted);

        ResponseCookie stateCookie = ResponseCookie.from(OAUTH_STATE_COOKIE, state.stateHash())
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/api/v1/auth/oauth/google")
                .maxAge(properties.getStateExpiryMinutes() * 60L)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, stateCookie.toString());

        return UriComponentsBuilder.fromUriString(properties.getAuthorizationUri())
                .queryParam("client_id", properties.getClientId().trim())
                .queryParam("redirect_uri", properties.getRedirectUri().trim())
                .queryParam("response_type", "code")
                .queryParam("scope", "openid email profile")
                .queryParam("state", state.rawState())
                .queryParam("nonce", state.nonce())
                .queryParam("code_challenge", state.codeChallenge())
                .queryParam("code_challenge_method", "S256")
                .queryParam("prompt", "select_account")
                .build()
                .encode()
                .toUri();
    }

    public URI handleAuthorizationCallback(
            String code,
            String state,
            String error,
            UserPrincipal currentPrincipal,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        String cookieStateHash = readCookie(request, OAUTH_STATE_COOKIE);
        clearStateCookie(response);

        // Trường hợp người dùng hủy đăng nhập trên màn hình Google (TC16)
        if (StringUtils.hasText(error)) {
            OAuthMode mode = stateService.consumeIfPresentOnCancel(state);
            String target = mode == OAuthMode.LINK ? "/account" : "/login";
            String errorCode = "access_denied".equalsIgnoreCase(error) ? "GOOGLE_CANCELLED" : "GOOGLE_AUTH_FAILED";
            return buildFrontendErrorRedirect(target, errorCode);
        }

        OAuthAuthorizationRequest authReq;
        try {
            authReq = stateService.consumeState(state, cookieStateHash);
        } catch (BadRequestException ex) {
            return buildFrontendErrorRedirect("/login", ex.getCode());
        }

        String fallbackPath = authReq.getMode() == OAuthMode.LINK ? "/account" : "/login";

        if (!StringUtils.hasText(code)) {
            return buildFrontendErrorRedirect(fallbackPath, "GOOGLE_AUTH_FAILED");
        }

        try {
            String rawIdToken = tokenExchanger.exchangeCodeForIdToken(
                    code.trim(),
                    authReq.getCodeVerifier(),
                    properties.getRedirectUri().trim()
            );
            GoogleIdentityClaims claims = idTokenVerifier.verify(rawIdToken, authReq.getNonce());

            if (authReq.getMode() == OAuthMode.LINK) {
                if (currentPrincipal == null
                        || authReq.getInitiatingUserId() == null
                        || !currentPrincipal.getId().equals(authReq.getInitiatingUserId())) {
                    return buildFrontendErrorRedirect("/login", "AUTH_REQUIRED_FOR_LINK");
                }
                if (!claims.emailVerified()) {
                    return buildFrontendErrorRedirect("/account", "GOOGLE_EMAIL_NOT_VERIFIED");
                }
                userService.linkGoogleProvider(
                        currentPrincipal.getId(),
                        claims.sub(),
                        claims.email(),
                        claims.picture(),
                        false
                );
                return UriComponentsBuilder.fromUriString(trimTrailingSlash(properties.getFrontendBaseUrl()))
                        .path(authReq.getReturnPath())
                        .queryParam("oauthLinked", "1")
                        .build()
                        .toUri();
            }

            GoogleAuthResultResponse result = processGoogleLoginIdentity(claims, request, response, authReq.acceptance());
            if ("LINK_REQUIRED".equals(result.status())) {
                return UriComponentsBuilder.fromUriString(trimTrailingSlash(properties.getFrontendBaseUrl()))
                        .path("/oauth/link")
                        .queryParam("token", result.linkToken())
                        .build()
                        .toUri();
            }
            return UriComponentsBuilder.fromUriString(trimTrailingSlash(properties.getFrontendBaseUrl()))
                    .path(authReq.getReturnPath())
                    .build()
                    .toUri();
        } catch (ForbiddenException ex) {
            return buildFrontendErrorRedirect(fallbackPath, ex.getCode());
        } catch (ConflictException ex) {
            return buildFrontendErrorRedirect(fallbackPath, ex.getCode());
        } catch (UnauthorizedException ex) {
            return buildFrontendErrorRedirect(fallbackPath, ex.getCode());
        } catch (BadRequestException ex) {
            return buildFrontendErrorRedirect("CONSENT_REQUIRED".equals(ex.getCode()) ? "/register" : fallbackPath, ex.getCode());
        } catch (RuntimeException ex) {
            log.error("Unexpected failure during Google OAuth callback", ex);
            return buildFrontendErrorRedirect(fallbackPath, "GOOGLE_AUTH_FAILED");
        }
    }

    public GoogleAuthResultResponse authenticateWithIdToken(
            String rawIdToken, String policyVersion,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        GoogleIdentityClaims claims = idTokenVerifier.verify(rawIdToken, null);
        return processGoogleLoginIdentity(claims, httpRequest, httpResponse,
                policyVersion == null ? null : Acceptance.accept(policyVersion));
    }

    public LinkChallengeInfoResponse getLinkChallengeInfo(String rawToken) {
        return linkChallengeService.getChallengeInfo(rawToken);
    }

    public UserProfileResponse confirmAccountLink(
            ConfirmAccountLinkRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        User linkedUser = linkChallengeService.verifyPasswordAndLink(request.linkToken(), request.password());
        sessionService.establishSessionForUser(linkedUser, httpRequest, httpResponse);
        return userService.toUserProfile(linkedUser);
    }

    /**
     * Luồng xử lý cốt lõi cho danh tính Google đã được xác minh chữ ký & claim.
     * Lưu ý: Không đặt @Transactional ở đây để có thể xử lý race condition (DataIntegrityViolationException)
     * an toàn bằng transaction độc lập của UserService.
     */
    private GoogleAuthResultResponse processGoogleLoginIdentity(
            GoogleIdentityClaims claims,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse, Acceptance accepted
    ) {
        // Trường hợp 3 & Trường hợp 7: Luôn tìm theo Google sub trước (không phụ thuộc email)
        Optional<User> existingBySub = userService.findAndRefreshUserByGoogleSub(claims.sub(), claims.email());
        if (existingBySub.isPresent()) {
            User linkedUser = existingBySub.get();
            enforceStudentActive(linkedUser);
            sessionService.establishSessionForUser(linkedUser, httpRequest, httpResponse);
            return GoogleAuthResultResponse.authenticated(userService.toUserProfile(linkedUser));
        }

        // Trường hợp 1 & Trường hợp 5: Kiểm tra trùng email với tài khoản hiện có -> KHÔNG tự động liên kết
        Optional<User> existingByEmail = userService.findByEmail(claims.email());
        if (existingByEmail.isPresent()) {
            User existingUser = existingByEmail.get();
            enforceStudentActive(existingUser);
            if (!claims.emailVerified()) {
                throw new ForbiddenException(
                        "GOOGLE_EMAIL_NOT_VERIFIED",
                        "Tài khoản Google của bạn chưa xác minh email nên không thể liên kết với tài khoản hiện có."
                );
            }
            AccountLinkChallengeService.CreatedChallenge challenge =
                    linkChallengeService.createChallenge(existingUser, claims);
            return GoogleAuthResultResponse.linkRequired(
                    challenge.rawToken(),
                    existingUser.getEmail(),
                    existingUser.isEmailVerified(),
                    challenge.expiresAt()
            );
        }

        // Trường hợp 2 & Trường hợp 5: Chỉ tạo tài khoản mới đã xác minh khi Google xác minh email
        if (!claims.emailVerified()) {
            throw new ForbiddenException(
                    "GOOGLE_EMAIL_NOT_VERIFIED",
                    "Email trên tài khoản Google của bạn chưa được xác minh. Vui lòng xác minh email trên Google trước khi tiếp tục."
            );
        }

        if (accepted == null) throw Acceptance.missing();
        try {
            User createdUser = userService.createGoogleUser(
                    claims.email(),
                    claims.name(),
                    claims.picture(),
                    true,
                    claims.sub(), accepted.requireCurrent()
            );
            // Xóa đăng ký chờ chưa xác thực OTP (nếu có) để chặn hoàn toàn Pre-hijacking và không để lại rác
            pendingRegistrationService.deleteIfExists(claims.email());
            sessionService.establishSessionForUser(createdUser, httpRequest, httpResponse);
            return GoogleAuthResultResponse.authenticated(userService.toUserProfile(createdUser));
        } catch (DataIntegrityViolationException raceEx) {
            // Xử lý race condition khi nhiều request đăng nhập Google đồng thời (TC15)
            Optional<User> racedBySub = userService.findAndRefreshUserByGoogleSub(claims.sub(), claims.email());
            if (racedBySub.isPresent()) {
                User racedUser = racedBySub.get();
                enforceStudentActive(racedUser);
                sessionService.establishSessionForUser(racedUser, httpRequest, httpResponse);
                return GoogleAuthResultResponse.authenticated(userService.toUserProfile(racedUser));
            }

            Optional<User> racedByEmail = userService.findByEmail(claims.email());
            if (racedByEmail.isPresent()) {
                User racedEmailUser = racedByEmail.get();
                enforceStudentActive(racedEmailUser);
                AccountLinkChallengeService.CreatedChallenge challenge =
                        linkChallengeService.createChallenge(racedEmailUser, claims);
                return GoogleAuthResultResponse.linkRequired(
                        challenge.rawToken(),
                        racedEmailUser.getEmail(),
                        racedEmailUser.isEmailVerified(),
                        challenge.expiresAt()
                );
            }
            throw raceEx;
        }
    }

    private void enforceStudentActive(User user) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException(
                    "ACCOUNT_DISABLED",
                    "Tài khoản của bạn hiện đang bị vô hiệu hóa."
            );
        }
        if (user.getRole() != UserRole.STUDENT) {
            throw new ForbiddenException(
                    "OAUTH_ROLE_NOT_ALLOWED",
                    "Tài khoản quản trị không hỗ trợ đăng nhập qua Google OAuth."
            );
        }
    }

    private URI buildFrontendErrorRedirect(String path, String errorCode) {
        return UriComponentsBuilder.fromUriString(trimTrailingSlash(properties.getFrontendBaseUrl()))
                .path(path)
                .queryParam("oauthError", errorCode)
                .build()
                .toUri();
    }

    private static String sanitizeReturnPath(String requested, String defaultPath) {
        if (!StringUtils.hasText(requested)) {
            return defaultPath;
        }
        String trimmed = requested.trim();
        if (!trimmed.startsWith("/") || trimmed.startsWith("//") || trimmed.contains("://") || trimmed.contains("\\")) {
            return defaultPath;
        }
        for (String allowed : ALLOWED_RETURN_PREFIXES) {
            if (trimmed.equals(allowed) || trimmed.startsWith(allowed + "/")) {
                return trimmed;
            }
        }
        return defaultPath;
    }

    private static String trimTrailingSlash(String url) {
        if (url == null) {
            return "";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String readCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void clearStateCookie(HttpServletResponse response) {
        ResponseCookie cleared = ResponseCookie.from(OAUTH_STATE_COOKIE, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Lax")
                .path("/api/v1/auth/oauth/google")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cleared.toString());
    }
}
