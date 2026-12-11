package com.cohortprep.trolyonthi.admin;

import com.cohortprep.trolyonthi.admin.dto.AdminOverviewResponse;
import com.cohortprep.trolyonthi.courses.ChapterRepository;
import com.cohortprep.trolyonthi.courses.CourseRepository;
import com.cohortprep.trolyonthi.users.UserRole;
import com.cohortprep.trolyonthi.users.UserService;
import com.cohortprep.trolyonthi.users.UserStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final UserService userService;
    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;

    public AdminService(
            UserService userService,
            CourseRepository courseRepository,
            ChapterRepository chapterRepository
    ) {
        this.userService = userService;
        this.courseRepository = courseRepository;
        this.chapterRepository = chapterRepository;
    }

    @Transactional(readOnly = true)
    public AdminOverviewResponse getOverview() {
        long totalStudentAccounts = userService.countByRole(UserRole.STUDENT);
        long activeStudentAccounts = userService.countByRoleAndStatus(UserRole.STUDENT, UserStatus.ACTIVE);
        long totalAdminAccounts = userService.countByRole(UserRole.ADMIN);
        long totalCourses = courseRepository.count();
        long totalChapters = chapterRepository.count();

        return new AdminOverviewResponse(
                totalStudentAccounts,
                activeStudentAccounts,
                totalAdminAccounts,
                totalCourses,
                totalChapters
        );
    }
}
