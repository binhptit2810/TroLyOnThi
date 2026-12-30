package com.cohortprep.trolyonthi.users;

import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ConflictException;
import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final AuthProviderRepository authProviderRepository;

    private final org.springframework.context.ApplicationEventPublisher events;

    public UserService(org.springframework.context.ApplicationEventPublisher events, UserRepository userRepository, AuthProviderRepository authProviderRepository) {
        this.events = events;
        this.userRepository = userRepository;
        this.authProviderRepository = authProviderRepository;
    }

    public static String normalizeEmail(String rawEmail) {
        if (rawEmail == null) {
            return "";
        }
        return rawEmail.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public Optional<User> findByEmail(String rawEmail) {
        return userRepository.findByEmail(normalizeEmail(rawEmail));
    }

    @Transactional(readOnly = true)
    public User getById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Không tìm thấy tài khoản người dùng."));
    }

    @Transactional(readOnly = true)
    public List<AuthProvider> getLinkedProviders(Long userId) {
        return authProviderRepository.findByUserIdOrderByCreatedAtAscIdAsc(userId);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse toUserProfile(User user) {
        return UserProfileResponse.from(user, getLinkedProviders(user.getId()));
    }

    @Transactional
    public Optional<User> findAndRefreshUserByGoogleSub(String googleSub, String latestGoogleEmail) {
        Optional<AuthProvider> providerOpt = authProviderRepository
                .findByProviderAndProviderUserId(AuthProviderType.GOOGLE, googleSub);
        if (providerOpt.isEmpty()) {
            return Optional.empty();
        }
        AuthProvider provider = providerOpt.get();
        String normalizedLatest = normalizeEmail(latestGoogleEmail);
        if (!normalizedLatest.isBlank() && !normalizedLatest.equals(provider.getProviderEmail())) {
            // Chỉ cập nhật email hiển thị phía provider, KHÔNG ghi đè users.email chính (Case 7)
            provider.updateProviderEmail(normalizedLatest);
            authProviderRepository.saveAndFlush(provider);
        }
        Long userId = provider.getUser().getId();
        return userRepository.findById(userId);
    }

    @Transactional
    public User createUser(String rawEmail, String rawDisplayName, String passwordHash, UserRole role) {
        return createUser(rawEmail, rawDisplayName, passwordHash, role, false);
    }

    @Transactional(readOnly = true)
    public void ensureEmailAvailableForRegistration(String rawEmail) {
        String normalizedEmail = normalizeEmail(rawEmail);
        Optional<User> existingOpt = userRepository.findByEmail(normalizedEmail);
        if (existingOpt.isPresent()) {
            User existing = existingOpt.get();
            boolean hasGoogleOnly = !existing.hasPassword()
                    && authProviderRepository.findByUserIdAndProvider(existing.getId(), AuthProviderType.GOOGLE).isPresent();
            if (hasGoogleOnly) {
                throw new ConflictException(
                        "EMAIL_REGISTERED_WITH_GOOGLE",
                        "Email này đã được đăng ký bằng Google. Vui lòng đăng nhập bằng Google, sau đó bạn có thể thiết lập mật khẩu trong mục Tài khoản & Bảo mật."
                );
            }
            throw new ConflictException(
                    "EMAIL_ALREADY_EXISTS",
                    "Email này đã được đăng ký. Vui lòng dùng email khác hoặc đăng nhập."
            );
        }
    }

    @Transactional
    public User createUser(
            String rawEmail,
            String rawDisplayName,
            String passwordHash,
            UserRole role,
            boolean emailVerified
    ) {
        String normalizedEmail = normalizeEmail(rawEmail);
        String trimmedDisplayName = rawDisplayName.trim();

        ensureEmailAvailableForRegistration(normalizedEmail);

        try {
            User user = new User(
                    normalizedEmail,
                    trimmedDisplayName,
                    passwordHash,
                    role,
                    UserStatus.ACTIVE,
                    emailVerified
            );
            User saved = userRepository.saveAndFlush(user);
            ensureLocalProviderRow(saved);
            return saved;
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException(
                    "EMAIL_ALREADY_EXISTS",
                    "Email này đã được đăng ký. Vui lòng dùng email khác hoặc đăng nhập."
            );
        }
    }

    @Transactional
    public User createGoogleUser(
            String rawEmail,
            String rawDisplayName,
            String avatarUrl,
            boolean emailVerified,
            String googleSub
    ) {
        String normalizedEmail = normalizeEmail(rawEmail);
        String displayName = (rawDisplayName == null || rawDisplayName.isBlank())
                ? deriveDisplayNameFromEmail(normalizedEmail)
                : trimDisplayName(rawDisplayName);

        // Không tạo mật khẩu ngẫu nhiên hay mặc định: password_hash = null
        User user = new User(
                normalizedEmail,
                displayName,
                null,
                UserRole.STUDENT,
                UserStatus.ACTIVE,
                emailVerified,
                avatarUrl
        );
        User saved = userRepository.saveAndFlush(user);

        AuthProvider googleProvider = new AuthProvider(
                saved,
                AuthProviderType.GOOGLE,
                googleSub,
                normalizedEmail
        );
        authProviderRepository.saveAndFlush(googleProvider);
        return saved;
    }

    @Transactional
    public User linkGoogleProvider(
            Long userId,
            String googleSub,
            String googleEmail,
            String avatarUrl,
            boolean markEmailVerified
    ) {
        User user = getById(userId);
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("ACCOUNT_DISABLED", "Tài khoản của bạn hiện đang bị vô hiệu hóa.");
        }
        if (user.getRole() != UserRole.STUDENT) {
            throw new ForbiddenException("OAUTH_ROLE_NOT_ALLOWED", "Tài khoản quản trị không hỗ trợ liên kết Google OAuth.");
        }

        String normalizedGoogleEmail = normalizeEmail(googleEmail);

        Optional<AuthProvider> existingBySub = authProviderRepository
                .findByProviderAndProviderUserId(AuthProviderType.GOOGLE, googleSub);
        if (existingBySub.isPresent()) {
            AuthProvider found = existingBySub.get();
            if (!found.getUser().getId().equals(user.getId())) {
                throw new ConflictException(
                        "GOOGLE_ACCOUNT_ALREADY_LINKED",
                        "Tài khoản Google này đã được liên kết với một tài khoản khác. Hệ thống không tự động gộp tài khoản."
                );
            }
            if (!normalizedGoogleEmail.equals(found.getProviderEmail())) {
                found.updateProviderEmail(normalizedGoogleEmail);
                authProviderRepository.saveAndFlush(found);
            }
            user.updateAvatarUrlIfEmpty(avatarUrl);
            if (markEmailVerified && !user.isEmailVerified()) {
                user.markEmailVerified();
            }
            return userRepository.saveAndFlush(user);
        }

        Optional<AuthProvider> existingGoogleForUser = authProviderRepository
                .findByUserIdAndProvider(user.getId(), AuthProviderType.GOOGLE);
        if (existingGoogleForUser.isPresent()) {
            throw new ConflictException(
                    "GOOGLE_PROVIDER_ALREADY_LINKED",
                    "Tài khoản này đã được liên kết với một tài khoản Google khác. Vui lòng hủy liên kết cũ trước."
            );
        }

        try {
            AuthProvider provider = new AuthProvider(
                    user,
                    AuthProviderType.GOOGLE,
                    googleSub,
                    normalizedGoogleEmail
            );
            authProviderRepository.saveAndFlush(provider);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException(
                    "GOOGLE_ACCOUNT_ALREADY_LINKED",
                    "Tài khoản Google này đã được liên kết với một tài khoản khác."
            );
        }

        user.updateAvatarUrlIfEmpty(avatarUrl);
        if (markEmailVerified && !user.isEmailVerified()) {
            user.markEmailVerified();
        }
        return userRepository.saveAndFlush(user);
    }

    @Transactional
    public void unlinkGoogleProvider(Long userId) {
        User user = getById(userId);
        Optional<AuthProvider> googleOpt = authProviderRepository
                .findByUserIdAndProvider(user.getId(), AuthProviderType.GOOGLE);
        if (googleOpt.isEmpty()) {
            throw new BadRequestException(
                    "GOOGLE_NOT_LINKED",
                    "Tài khoản của bạn hiện chưa liên kết với Google."
            );
        }

        long totalProviders = authProviderRepository.countByUserId(user.getId());
        if (!user.hasPassword() || totalProviders <= 1) {
            throw new BadRequestException(
                    "CANNOT_UNLINK_LAST_PROVIDER",
                    "Không thể hủy liên kết Google vì đây là phương thức đăng nhập duy nhất của bạn. Vui lòng thiết lập mật khẩu trước."
            );
        }

        authProviderRepository.delete(googleOpt.get());
        authProviderRepository.flush();
    }

    private User lockCredentials(Long id) {
        return userRepository.lockCredentials(id).orElseThrow(() ->
                new ResourceNotFoundException("USER_NOT_FOUND", "Không tìm thấy tài khoản."));
    }

    private void revoke(User user, jakarta.servlet.http.HttpSession keep) {
        events.publishEvent(new com.cohortprep.trolyonthi.auth.LiveSessions.Revocation(
                user.getId(), user.getSessionVersion(), keep));
    }

    @Transactional
    public User setLocalPassword(Long userId, String encodedPassword, long version, jakarta.servlet.http.HttpSession keep) {
        User user = lockCredentials(userId);
        if (user.getSessionVersion() != version || user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenException("SESSION_EXPIRED", "Phiên đã hết hạn. Hãy đăng nhập lại.");
        }
        user.updatePasswordHash(encodedPassword);
        revoke(user, keep);
        User saved = userRepository.saveAndFlush(user);
        ensureLocalProviderRow(saved);
        return saved;
    }

    @Transactional
    public boolean ensureBootstrapAdmin(String rawEmail, String rawDisplayName, String passwordHash) {
        String normalizedEmail = normalizeEmail(rawEmail);
        Optional<User> existing = userRepository.findByEmail(normalizedEmail);
        if (existing.isPresent()) {
            User admin = existing.get();
            if (!admin.isEmailVerified()) {
                admin.markEmailVerified();
                userRepository.saveAndFlush(admin);
            }
            ensureLocalProviderRow(admin);
            return false;
        }
        String displayName = (rawDisplayName == null || rawDisplayName.isBlank())
                ? "Quản trị viên TroLyOnThi"
                : rawDisplayName.trim();
        try {
            User admin = new User(normalizedEmail, displayName, passwordHash, UserRole.ADMIN, UserStatus.ACTIVE, true);
            User saved = userRepository.saveAndFlush(admin);
            ensureLocalProviderRow(saved);
            return true;
        } catch (DataIntegrityViolationException ex) {
            return false;
        }
    }

    @Transactional
    public User markEmailVerified(Long userId) {
        User user = getById(userId);
        if (!user.isEmailVerified()) {
            user.markEmailVerified();
            return userRepository.saveAndFlush(user);
        }
        return user;
    }

    @Transactional
    public User resetPasswordAndVerify(Long userId, String encodedPassword) {
        User user = lockCredentials(userId);
        user.updatePasswordHash(encodedPassword);
        revoke(user, null);
        user.markEmailVerified();
        User saved = userRepository.saveAndFlush(user);
        ensureLocalProviderRow(saved);
        return saved;
    }

    @Transactional(readOnly = true)
    public long countByRole(UserRole role) {
        return userRepository.countByRole(role);
    }

    @Transactional(readOnly = true)
    public long countByRoleAndStatus(UserRole role, UserStatus status) {
        return userRepository.countByRoleAndStatus(role, status);
    }

    @Transactional(readOnly = true)
    public List<User> searchUsers(String search, UserRole role, UserStatus status) {
        return userRepository.searchUsers(search == null ? "" : search.strip(), role, status);
    }

    @Transactional(readOnly = true)
    public boolean isActive(Long userId) {
        return userRepository.existsByIdAndStatus(userId, UserStatus.ACTIVE);
    }

    @Transactional
    public User updateStatus(Long actingAdminId, Long targetUserId, UserStatus newStatus, String lockReason) {
        User target = lockCredentials(targetUserId);
        if (target.getId().equals(actingAdminId) && newStatus != UserStatus.ACTIVE) {
            throw new ForbiddenException(
                    "CANNOT_DISABLE_SELF",
                    "Bạn không thể tự khóa tài khoản quản trị đang đăng nhập."
            );
        }
        target.updateStatus(newStatus, lockReason);
        if (newStatus == UserStatus.DISABLED) revoke(target, null);
        return userRepository.saveAndFlush(target);
    }

    private void ensureLocalProviderRow(User user) {
        if (!user.hasPassword()) {
            return;
        }
        if (authProviderRepository.findByUserIdAndProvider(user.getId(), AuthProviderType.LOCAL).isEmpty()) {
            AuthProvider local = new AuthProvider(
                    user,
                    AuthProviderType.LOCAL,
                    "local:" + user.getId(),
                    user.getEmail()
            );
            authProviderRepository.saveAndFlush(local);
        }
    }

    private static String deriveDisplayNameFromEmail(String normalizedEmail) {
        int at = normalizedEmail.indexOf('@');
        String local = at > 0 ? normalizedEmail.substring(0, at) : "Người học";
        return trimDisplayName(local.length() < 2 ? "Người học" : local);
    }

    private static String trimDisplayName(String raw) {
        String trimmed = raw.trim();
        return trimmed.length() > 120 ? trimmed.substring(0, 120) : trimmed;
    }
}
