package com.cohortprep.trolyonthi.admin;

import com.cohortprep.trolyonthi.admin.dto.AdminOverviewResponse;
import com.cohortprep.trolyonthi.admin.dto.AdminUserSummaryResponse;
import com.cohortprep.trolyonthi.cohorts.CohortMemberRepository;
import com.cohortprep.trolyonthi.cohorts.CohortRepository;
import com.cohortprep.trolyonthi.courses.ChapterRepository;
import com.cohortprep.trolyonthi.courses.CourseRepository;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserRole;
import com.cohortprep.trolyonthi.users.UserService;
import com.cohortprep.trolyonthi.users.UserStatus;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final UserService userService;
    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final CohortRepository cohortRepository;
    private final CohortMemberRepository cohortMemberRepository;

    public AdminService(
            UserService userService,
            CourseRepository courseRepository,
            ChapterRepository chapterRepository,
            CohortRepository cohortRepository,
            CohortMemberRepository cohortMemberRepository
    ) {
        this.userService = userService;
        this.courseRepository = courseRepository;
        this.chapterRepository = chapterRepository;
        this.cohortRepository = cohortRepository;
        this.cohortMemberRepository = cohortMemberRepository;
    }

    @Transactional(readOnly = true)
    public AdminOverviewResponse getOverview() {
        long totalStudentAccounts = userService.countByRole(UserRole.STUDENT);
        long activeStudentAccounts = userService.countByRoleAndStatus(UserRole.STUDENT, UserStatus.ACTIVE);
        long totalAdminAccounts = userService.countByRole(UserRole.ADMIN);
        long totalCourses = courseRepository.count();
        long totalChapters = chapterRepository.count();
        long totalCohorts = cohortRepository.count();

        return new AdminOverviewResponse(
                totalStudentAccounts,
                activeStudentAccounts,
                totalAdminAccounts,
                totalCourses,
                totalChapters,
                totalCohorts
        );
    }

    @Transactional(readOnly = true)
    public List<AdminUserSummaryResponse> listUsers(String search, UserRole role, UserStatus status) {
        List<User> allUsers = userService.listAllUsers();
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<User> filtered = allUsers.stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> status == null || u.getStatus() == status)
                .filter(u -> query.isEmpty()
                        || u.getDisplayName().toLowerCase(Locale.ROOT).contains(query)
                        || u.getEmail().toLowerCase(Locale.ROOT).contains(query))
                .toList();

        if (filtered.isEmpty()) {
            return List.of();
        }

        List<Long> userIds = filtered.stream().map(User::getId).toList();
        Map<Long, Long> courseCounts = new HashMap<>();
        for (Object[] row : courseRepository.countGroupedByOwnerIds(userIds)) {
            courseCounts.put((Long) row[0], (Long) row[1]);
        }
        Map<Long, Long> cohortCounts = new HashMap<>();
        for (Object[] row : cohortMemberRepository.countGroupedByUserIds(userIds)) {
            cohortCounts.put((Long) row[0], (Long) row[1]);
        }

        return filtered.stream()
                .map(u -> AdminUserSummaryResponse.from(
                        u,
                        courseCounts.getOrDefault(u.getId(), 0L),
                        cohortCounts.getOrDefault(u.getId(), 0L)
                ))
                .toList();
    }

    @Transactional
    public AdminUserSummaryResponse updateUserStatus(Long actingAdminId, Long targetUserId, UserStatus newStatus) {
        User updated = userService.updateStatus(actingAdminId, targetUserId, newStatus);
        long courseCount = courseRepository.countGroupedByOwnerIds(List.of(updated.getId()))
                .stream()
                .mapToLong(row -> (Long) row[1])
                .findFirst()
                .orElse(0L);
        long cohortCount = cohortMemberRepository.countGroupedByUserIds(List.of(updated.getId()))
                .stream()
                .mapToLong(row -> (Long) row[1])
                .findFirst()
                .orElse(0L);
        return AdminUserSummaryResponse.from(updated, courseCount, cohortCount);
    }
}
