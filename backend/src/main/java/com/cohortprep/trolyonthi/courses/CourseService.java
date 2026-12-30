package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.courses.dto.ChapterResponse;
import com.cohortprep.trolyonthi.courses.dto.CourseDetailResponse;
import com.cohortprep.trolyonthi.courses.dto.CourseOutlineRow;
import com.cohortprep.trolyonthi.courses.dto.CourseSummaryResponse;
import com.cohortprep.trolyonthi.courses.dto.CreateCourseRequest;
import com.cohortprep.trolyonthi.courses.dto.RenameCourseRequest;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserService;
import com.cohortprep.trolyonthi.courses.dto.SessionRequest;
import com.cohortprep.trolyonthi.courses.dto.SessionResponse;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CourseService {

    private final CourseRepository courseRepository;
    private final ChapterRepository chapterRepository;
    private final UserService userService;
    private final CourseSessionRepository sessions;

    private final TrashService trash;

    public CourseService(
            TrashService trash,
            CourseRepository courseRepository,
            ChapterRepository chapterRepository,
            CourseSessionRepository sessions,
            UserService userService
    ) {
        this.trash = trash;
        this.courseRepository = courseRepository;
        this.chapterRepository = chapterRepository;
        this.userService = userService;
        this.sessions = sessions;
    }

    @Transactional(readOnly = true)
    public List<CourseSummaryResponse> listMyCourses(Long ownerId) {
        List<Course> courses = courseRepository.findAllByOwnerIdOrderByCreatedAtDescIdDesc(ownerId);
        if (courses.isEmpty()) {
            return List.of();
        }

        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        Map<Long, Long> sessionCounts = new HashMap<>();
        for (Object[] row : sessions.countsByCourse(courseIds)) {
            sessionCounts.put((Long) row[0], (Long) row[1]);
        }
        Map<Long, Long> chapterCounts = new HashMap<>();
        for (Object[] row : chapterRepository.countGroupedByCourseIds(courseIds)) {
            chapterCounts.put((Long) row[0], (Long) row[1]);
        }

        return courses.stream()
                .map(course -> CourseSummaryResponse.from(course, sessionCounts.getOrDefault(course.getId(), 0L),
                        chapterCounts.getOrDefault(course.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CourseOutlineRow> outline(Long ownerId, Long courseId) {
        getOwnedCourse(courseId, ownerId);
        return sessions.outline(ownerId, courseId);
    }

    @Transactional
    public CourseSummaryResponse createCourse(Long ownerId, CreateCourseRequest request) {
        User owner = userService.getById(ownerId);
        Course course = new Course(owner, request.name().trim());
        Course saved = courseRepository.saveAndFlush(course);
        return CourseSummaryResponse.from(saved, 0L, 0L);
    }

    @Transactional(readOnly = true)
    public CourseDetailResponse getCourseDetail(Long ownerId, Long courseId) {
        Course course = getOwnedCourse(courseId, ownerId);
        List<ChapterResponse> chapters = chapterRepository.findAllByCourseIdOrderByPositionAscIdAsc(course.getId())
                .stream()
                .map(ChapterResponse::from)
                .toList();
        List<SessionResponse> groups = sessions.findAllByCourseIdOrderByIdAsc(courseId).stream()
                .map(SessionResponse::from).toList();
        return CourseDetailResponse.from(course, groups, chapters);
    }

    @Transactional
    public SessionResponse createSession(Long ownerId, Long courseId, SessionRequest request) {
        Course course = getOwnedCourse(courseId, ownerId);
        return SessionResponse.from(sessions.saveAndFlush(new CourseSession(course, request.name())));
    }

    @Transactional
    public SessionResponse renameSession(Long ownerId, Long courseId, Long sessionId, SessionRequest request) {
        getOwnedCourse(courseId, ownerId);
        CourseSession session = requireSession(courseId, sessionId);
        session.rename(request.name());
        return SessionResponse.from(session);
    }

    @Transactional
    public void deleteSession(Long ownerId, Long courseId, Long sessionId) {
        getOwnedCourse(courseId, ownerId);
        requireSession(courseId, sessionId);
        trash.remove(TrashService.Kind.SESSION, sessionId);
    }

    CourseSession requireSession(Long courseId, Long sessionId) {
        return sessions.findByIdAndCourseId(sessionId, courseId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "SESSION_NOT_FOUND", "Không tìm thấy buổi học trong môn này."));
    }

    // Compatibility for clients created before sessions were introduced.
    CourseSession firstOrCreateSession(Course course) {
        return sessions.findFirstByCourseIdOrderByIdAsc(course.getId())
                .orElseGet(() -> sessions.saveAndFlush(new CourseSession(course, "Nội dung chung")));
    }

    @Transactional
    public CourseSummaryResponse renameCourse(Long ownerId, Long courseId, RenameCourseRequest request) {
        Course course = getOwnedCourse(courseId, ownerId);
        course.rename(request.name().trim());
        Course saved = courseRepository.saveAndFlush(course);
        long chapterCount = chapterRepository.countByCourseId(saved.getId());
        return CourseSummaryResponse.from(saved, sessions.countByCourseId(courseId), chapterCount);
    }

    @Transactional
    public void deleteCourse(Long ownerId, Long courseId) {
        Course course = getOwnedCourse(courseId, ownerId);
        trash.remove(TrashService.Kind.COURSE, course.getId());
    }

    @Transactional(readOnly = true)
    public Course getOwnedCourse(Long courseId, Long ownerId) {
        // Serialize structural changes with trash and restore, including concurrent child creation.
        boolean readOnly = org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly();
        Course course = (readOnly ? courseRepository.findById(courseId) : courseRepository.lockForWrite(courseId))
                .orElseThrow(() -> new ResourceNotFoundException("COURSE_NOT_FOUND", "Không tìm thấy môn học."));

        if (!course.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenException("COURSE_ACCESS_DENIED", "Bạn không có quyền truy cập hoặc chỉnh sửa môn học này.");
        }
        return course;
    }
}
