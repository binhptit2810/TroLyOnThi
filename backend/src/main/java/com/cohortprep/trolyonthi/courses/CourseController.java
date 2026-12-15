package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.courses.dto.CourseDetailResponse;
import com.cohortprep.trolyonthi.courses.dto.CourseSummaryResponse;
import com.cohortprep.trolyonthi.courses.dto.CreateCourseRequest;
import com.cohortprep.trolyonthi.courses.dto.RenameCourseRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping
    public List<CourseSummaryResponse> listCourses(@AuthenticationPrincipal UserPrincipal principal) {
        return courseService.listMyCourses(principal.getId());
    }

    @PostMapping
    public ResponseEntity<CourseSummaryResponse> createCourse(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateCourseRequest request
    ) {
        CourseSummaryResponse created = courseService.createCourse(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{courseId}")
    public CourseDetailResponse getCourseDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId
    ) {
        return courseService.getCourseDetail(principal.getId(), courseId);
    }

    @PatchMapping("/{courseId}")
    public CourseSummaryResponse renameCourse(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId,
            @Valid @RequestBody RenameCourseRequest request
    ) {
        return courseService.renameCourse(principal.getId(), courseId, request);
    }

    @DeleteMapping("/{courseId}")
    public ResponseEntity<Void> deleteCourse(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId
    ) {
        courseService.deleteCourse(principal.getId(), courseId);
        return ResponseEntity.noContent().build();
    }
}
