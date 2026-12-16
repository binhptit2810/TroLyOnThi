package com.cohortprep.trolyonthi.account;

import com.cohortprep.trolyonthi.account.dto.AccountAuthMethodsResponse;
import com.cohortprep.trolyonthi.account.dto.LinkGoogleProviderRequest;
import com.cohortprep.trolyonthi.account.dto.SetPasswordRequest;
import com.cohortprep.trolyonthi.account.dto.UnlinkGoogleProviderRequest;
import com.cohortprep.trolyonthi.auth.EmailOtpService;
import com.cohortprep.trolyonthi.auth.OtpPurpose;
import com.cohortprep.trolyonthi.auth.dto.OtpDispatchResponse;
import com.cohortprep.trolyonthi.auth.oauth.GoogleIdTokenVerifier;
import com.cohortprep.trolyonthi.auth.oauth.GoogleIdentityClaims;
import com.cohortprep.trolyonthi.auth.oauth.GoogleOAuthProperties;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.UnauthorizedException;
import com.cohortprep.trolyonthi.users.AuthProvider;
import com.cohortprep.trolyonthi.users.AuthProviderType;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserProfileResponse;
import com.cohortprep.trolyonthi.users.UserRole;
import com.cohortprep.trolyonthi.users.UserService;
import com.cohortprep.trolyonthi.users.UserStatus;
import java.util.List;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AccountSecurityService {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final EmailOtpService emailOtpService;
    private final GoogleIdTokenVerifier googleIdTokenVerifier;
    private final GoogleOAuthProperties googleOAuthProperties;

    public AccountSecurityService(
            UserService userService,
            PasswordEncoder passwordEncoder,
            EmailOtpService emailOtpService,
            GoogleIdTokenVerifier googleIdTokenVerifier,
            GoogleOAuthProperties googleOAuthProperties
    ) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.emailOtpService = emailOtpService;
        this.googleIdTokenVerifier = googleIdTokenVerifier;
        this.googleOAuthProperties = googleOAuthProperties;
    }

    public AccountAuthMethodsResponse getAuthMethods(Long userId) {
        User user = requireActiveUser(userId);
        return buildAuthMethodsResponse(user);
    }

    public OtpDispatchResponse sendSetPasswordReauthOtp(Long userId) {
        User user = requireActiveUser(userId);
        if (user.hasPassword()) {
            throw new BadRequestException(
                    "PASSWORD_ALREADY_SET",
                    "Tài khoản của bạn đã có mật khẩu. Vui lòng sử dụng mật khẩu hiện tại để đổi mật khẩu."
            );
        }
        return emailOtpService.issueOtp(user, OtpPurpose.SET_PASSWORD, true);
    }

    public UserProfileResponse setOrChangePassword(Long userId, SetPasswordRequest request) {
        User user = requireActiveUser(userId);

        if (user.hasPassword()) {
            if (!StringUtils.hasText(request.currentPassword())
                    || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
                throw new UnauthorizedException(
                        "INVALID_CREDENTIALS",
                        "Mật khẩu hiện tại không chính xác."
                );
            }
        } else {
            // Tài khoản Google-only thiết lập mật khẩu lần đầu: bắt buộc xác thực lại qua mã OTP email
            if (!StringUtils.hasText(request.otp()) || !request.otp().trim().matches("^\\d{6}$")) {
                throw new BadRequestException(
                        "REAUTH_OTP_REQUIRED",
                        "Vui lòng nhập mã OTP 6 chữ số đã gửi tới email của bạn để xác nhận thiết lập mật khẩu."
                );
            }
            Long verifiedUserId = emailOtpService.verifyAndConsumeOtp(
                    user.getEmail(),
                    OtpPurpose.SET_PASSWORD,
                    request.otp()
            );
            if (!verifiedUserId.equals(user.getId())) {
                throw new UnauthorizedException("UNAUTHORIZED", "Mã xác thực không khớp với tài khoản hiện tại.");
            }
        }

        String encoded = passwordEncoder.encode(request.newPassword());
        User updated = userService.setLocalPassword(user.getId(), encoded);
        return userService.toUserProfile(updated);
    }

    public AccountAuthMethodsResponse linkGoogleWithIdToken(Long userId, LinkGoogleProviderRequest request) {
        User user = requireActiveUser(userId);
        if (user.getRole() != UserRole.STUDENT) {
            throw new ForbiddenException("OAUTH_ROLE_NOT_ALLOWED", "Tài khoản quản trị không hỗ trợ liên kết Google.");
        }
        if (user.hasPassword()) {
            if (!StringUtils.hasText(request.currentPassword())
                    || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
                throw new UnauthorizedException(
                        "INVALID_CREDENTIALS",
                        "Vui lòng nhập đúng mật khẩu hiện tại để xác thực trước khi liên kết Google."
                );
            }
        }

        GoogleIdentityClaims claims = googleIdTokenVerifier.verify(request.idToken(), null);
        if (!claims.emailVerified()) {
            throw new ForbiddenException(
                    "GOOGLE_EMAIL_NOT_VERIFIED",
                    "Tài khoản Google của bạn chưa xác minh địa chỉ email."
            );
        }

        User updated = userService.linkGoogleProvider(
                user.getId(),
                claims.sub(),
                claims.email(),
                claims.picture(),
                false
        );
        return buildAuthMethodsResponse(updated);
    }

    public AccountAuthMethodsResponse unlinkGoogle(Long userId, UnlinkGoogleProviderRequest request) {
        User user = requireActiveUser(userId);
        List<AuthProvider> providers = userService.getLinkedProviders(user.getId());

        boolean hasGoogle = providers.stream().anyMatch(p -> p.getProvider() == AuthProviderType.GOOGLE);
        if (!hasGoogle) {
            throw new BadRequestException("GOOGLE_NOT_LINKED", "Tài khoản của bạn chưa liên kết với Google.");
        }

        // Chặn hủy phương thức xác thực cuối cùng (TC18)
        if (!user.hasPassword() || providers.size() <= 1) {
            throw new BadRequestException(
                    "CANNOT_UNLINK_LAST_PROVIDER",
                    "Không thể hủy liên kết Google vì đây là phương thức đăng nhập duy nhất của bạn. Vui lòng thiết lập mật khẩu trước."
            );
        }

        String currentPassword = request != null ? request.currentPassword() : null;
        if (!StringUtils.hasText(currentPassword)
                || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new UnauthorizedException(
                    "INVALID_CREDENTIALS",
                    "Vui lòng nhập đúng mật khẩu hiện tại để xác nhận hủy liên kết Google."
            );
        }

        userService.unlinkGoogleProvider(user.getId());
        return buildAuthMethodsResponse(userService.getById(user.getId()));
    }

    private User requireActiveUser(Long userId) {
        User user = userService.getById(userId);
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new DisabledException("Account is disabled");
        }
        return user;
    }

    private AccountAuthMethodsResponse buildAuthMethodsResponse(User user) {
        List<AuthProvider> providers = userService.getLinkedProviders(user.getId());
        AuthProvider google = providers.stream()
                .filter(p -> p.getProvider() == AuthProviderType.GOOGLE)
                .findFirst()
                .orElse(null);

        boolean googleLinked = google != null;
        boolean canUnlinkGoogle = googleLinked && user.hasPassword() && providers.size() > 1;

        List<AccountAuthMethodsResponse.AuthMethodItem> items = providers.stream()
                .map(p -> new AccountAuthMethodsResponse.AuthMethodItem(
                        p.getProvider().name(),
                        p.getProviderEmail(),
                        p.getCreatedAt()
                ))
                .toList();

        return new AccountAuthMethodsResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getAvatarUrl(),
                user.isEmailVerified(),
                user.hasPassword(),
                googleLinked,
                google != null ? google.getProviderEmail() : null,
                googleOAuthProperties.isAuthorizationCodeConfigured(),
                canUnlinkGoogle,
                items
        );
    }
}
