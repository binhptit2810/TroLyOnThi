package com.cohortprep.trolyonthi.users;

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

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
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

    @Transactional
    public User createUser(String rawEmail, String rawDisplayName, String passwordHash, UserRole role) {
        return createUser(rawEmail, rawDisplayName, passwordHash, role, false);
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

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("EMAIL_ALREADY_EXISTS", "Email này đã được đăng ký. Vui lòng dùng email khác hoặc đăng nhập.");
        }

        try {
            User user = new User(
                    normalizedEmail,
                    trimmedDisplayName,
                    passwordHash,
                    role,
                    UserStatus.ACTIVE,
                    emailVerified
            );
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("EMAIL_ALREADY_EXISTS", "Email này đã được đăng ký. Vui lòng dùng email khác hoặc đăng nhập.");
        }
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
            return false;
        }
        String displayName = (rawDisplayName == null || rawDisplayName.isBlank())
                ? "Quản trị viên TroLyOnThi"
                : rawDisplayName.trim();
        try {
            User admin = new User(normalizedEmail, displayName, passwordHash, UserRole.ADMIN, UserStatus.ACTIVE, true);
            userRepository.saveAndFlush(admin);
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
        User user = getById(userId);
        user.updatePasswordHash(encodedPassword);
        user.markEmailVerified();
        return userRepository.saveAndFlush(user);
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
    public List<User> listAllUsers() {
        return userRepository.findAllByOrderByCreatedAtDescIdDesc();
    }

    @Transactional
    public User updateStatus(Long actingAdminId, Long targetUserId, UserStatus newStatus) {
        User target = getById(targetUserId);
        if (target.getId().equals(actingAdminId) && newStatus != UserStatus.ACTIVE) {
            throw new ForbiddenException(
                    "CANNOT_DISABLE_SELF",
                    "Bạn không thể tự khóa tài khoản quản trị đang đăng nhập."
            );
        }
        target.updateStatus(newStatus);
        return userRepository.saveAndFlush(target);
    }
}
