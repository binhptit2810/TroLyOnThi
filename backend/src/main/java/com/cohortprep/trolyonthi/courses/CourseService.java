package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.courses.dto.ChapterResponse;
import com.cohortprep.trolyonthi.courses.dto.CourseDetailResponse;
import com.cohortprep.trolyonthi.courses.dto.CourseSummaryResponse;
import com.cohortprep.trolyonthi.courses.dto.CreateCourseRequest;
import com.cohortprep.trolyonthi.courses.dto.RenameCourseRequest;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserService;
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

    public CourseService(
            CourseRepository courseRepository,
            ChapterRepository chapterRepository,
            UserService userService
    ) {
        this.courseRepository = courseRepository;
        this.chapterRepository = chapterRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<CourseSummaryResponse> listMyCourses(Long ownerId) {
        List<Course> courses = courseRepository.findAllByOwnerIdOrderByCreatedAtDescIdDesc(ownerId);
        if (courses.isEmpty()) {
            return List.of();
        }

        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        Map<Long, Long> chapterCounts = new HashMap<>();
        for (Object[] row : chapterRepository.countGroupedByCourseIds(courseIds)) {
            chapterCounts.put((Long) row[0], (Long) row[1]);
        }

        return courses.stream()
                .map(course -> CourseSummaryResponse.from(course, chapterCounts.getOrDefault(course.getId(), 0L)))
                .toList();
    }

    @Transactional
    public CourseSummaryResponse createCourse(Long ownerId, CreateCourseRequest request) {
        User owner = userService.getById(ownerId);
        Course course = new Course(owner, request.name().trim());
        Course saved = courseRepository.saveAndFlush(course);
        return CourseSummaryResponse.from(saved, 0L);
    }

    @Transactional(readOnly = true)
    public CourseDetailResponse getCourseDetail(Long ownerId, Long courseId) {
        Course course = getOwnedCourse(courseId, ownerId);
        List<ChapterResponse> chapters = chapterRepository.findAllByCourseIdOrderByPositionAscIdAsc(course.getId())
                .stream()
                .map(ChapterResponse::from)
                .toList();
        return CourseDetailResponse.from(course, chapters);
    }

    @Transactional
    public CourseSummaryResponse renameCourse(Long ownerId, Long courseId, RenameCourseRequest request) {
        Course course = getOwnedCourse(courseId, ownerId);
        course.rename(request.name().trim());
        Course saved = courseRepository.saveAndFlush(course);
        long chapterCount = chapterRepository.countByCourseId(saved.getId());
        return CourseSummaryResponse.from(saved, chapterCount);
    }

    @Transactional
    public void deleteCourse(Long ownerId, Long courseId) {
        Course course = getOwnedCourse(courseId, ownerId);
        chapterRepository.deleteAllByCourseId(course.getId());
        courseRepository.delete(course);
        courseRepository.flush();
    }

    @Transactional(readOnly = true)
    public Course getOwnedCourse(Long courseId, Long ownerId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("COURSE_NOT_FOUND", "Không tìm thấy môn học."));

        if (!course.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenException("COURSE_ACCESS_DENIED", "Bạn không có quyền truy cập hoặc chỉnh sửa môn học này.");
        }
        return course;
    }
}
