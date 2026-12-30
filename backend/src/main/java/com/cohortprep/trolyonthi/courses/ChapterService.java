package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.common.ConflictException;
import com.cohortprep.trolyonthi.progress.StudyStreakService;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.courses.dto.ChapterLectureResponse;
import com.cohortprep.trolyonthi.courses.dto.ChapterResponse;
import com.cohortprep.trolyonthi.courses.dto.CreateChapterRequest;
import com.cohortprep.trolyonthi.courses.dto.RenameChapterRequest;
import com.cohortprep.trolyonthi.courses.dto.StudyLesson;
import com.cohortprep.trolyonthi.courses.dto.UpdateChapterLectureRequest;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChapterService {

    private final CourseService courseService;
    private final ChapterRepository chapterRepository;

    private final StudyStreakService streaks;

    private final TrashService trash;

    public ChapterService(TrashService trash, CourseService courseService, ChapterRepository chapterRepository, StudyStreakService streaks) {
        this.trash = trash;
        this.streaks = streaks;
        this.courseService = courseService;
        this.chapterRepository = chapterRepository;
    }

    @Transactional(readOnly = true)
    public List<ChapterResponse> listChapters(Long ownerId, Long courseId) {
        Course course = courseService.getOwnedCourse(courseId, ownerId);
        return chapterRepository.findAllByCourseIdOrderByPositionAscIdAsc(course.getId())
                .stream()
                .map(ChapterResponse::from)
                .toList();
    }

    // Bound memory for large courses. The caller contacts the provider after this transaction ends.
    @Transactional(readOnly = true)
    public void readStudyLessons(Long ownerId, Long courseId, Consumer<StudyLesson> consume) {
        courseService.getOwnedCourse(courseId, ownerId);
        var page = PageRequest.of(0, 6);
        while (true) {
            var rows = chapterRepository.studyLessons(ownerId, courseId, page);
            rows.forEach(consume);
            if (rows.size() < page.getPageSize()) return;
            page = page.next();
        }
    }

    @Transactional
    public ChapterResponse createChapter(Long ownerId, Long courseId, CreateChapterRequest request) {
        Course course = courseService.getOwnedCourse(courseId, ownerId);

        int targetPosition = (request.position() != null)
                ? request.position()
                : chapterRepository.findMaxPositionByCourseId(course.getId()) + 1;

        if (chapterRepository.existsByCourseIdAndPosition(course.getId(), targetPosition)) {
            throw new ConflictException(
                    "CHAPTER_POSITION_CONFLICT",
                    "Vị trí bài học " + targetPosition + " đã tồn tại trong môn học này. Vui lòng chọn vị trí khác."
            );
        }

        try {
            CourseSession session = request.sessionId() == null
                    ? courseService.firstOrCreateSession(course)
                    : courseService.requireSession(courseId, request.sessionId());
            Chapter chapter = new Chapter(course, session, request.name(), targetPosition);
            Chapter saved = chapterRepository.saveAndFlush(chapter);
            return ChapterResponse.from(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException(
                    "CHAPTER_POSITION_CONFLICT",
                    "Vị trí bài học " + targetPosition + " đã tồn tại trong môn học này. Vui lòng thử lại."
            );
        }
    }

    @Transactional(readOnly = true)
    public ChapterLectureResponse getChapterLecture(Long ownerId, Long courseId, Long chapterId) {
        Chapter chapter = getOwnedChapter(ownerId, courseId, chapterId);
        return ChapterLectureResponse.from(chapter);
    }

    @Transactional
    public ChapterLectureResponse updateChapterLecture(
            Long ownerId,
            Long courseId,
            Long chapterId,
            UpdateChapterLectureRequest request
    ) {
        Chapter chapter = getOwnedChapter(ownerId, courseId, chapterId);
        if (chapter.getVersion() != request.version()) {
            throw new ConflictException("LECTURE_CONFLICT",
                    "Bài giảng đã thay đổi ở tab khác. Hãy sao chép nội dung đang soạn rồi tải lại trang.");
        }
        String previous = chapter.getLectureContent();
        chapter.updateLectureContent(request.lectureContent());
        boolean changed = chapter.isAutoSaved() || !java.util.Objects.equals(previous, chapter.getLectureContent());
        chapter.setAutoSaved(request.autoSave() && changed);
        Chapter saved = chapterRepository.saveAndFlush(chapter);
        if (!request.autoSave() && changed && saved.hasLectureContent()) {
            streaks.record(ownerId, saved.getLectureUpdatedAt());
        }
        return ChapterLectureResponse.from(saved);
    }

    @Transactional
    public ChapterResponse renameChapter(Long ownerId, Long courseId, Long chapterId, RenameChapterRequest request) {
        Chapter chapter = getOwnedChapter(ownerId, courseId, chapterId);
        if (request.sessionId() != null) {
            chapter.moveTo(courseService.requireSession(courseId, request.sessionId()));
        }
        chapter.rename(request.name());
        Chapter saved = chapterRepository.saveAndFlush(chapter);
        return ChapterResponse.from(saved);
    }

    @Transactional
    public void deleteChapter(Long ownerId, Long courseId, Long chapterId) {
        Chapter chapter = getOwnedChapter(ownerId, courseId, chapterId);
        trash.remove(TrashService.Kind.CHAPTER, chapter.getId());
    }

    private Chapter getOwnedChapter(Long ownerId, Long courseId, Long chapterId) {
        Course course = courseService.getOwnedCourse(courseId, ownerId);
        return chapterRepository.findByIdAndCourseId(chapterId, course.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CHAPTER_NOT_FOUND",
                        "Không tìm thấy bài học trong môn học này."
                ));
    }
}
