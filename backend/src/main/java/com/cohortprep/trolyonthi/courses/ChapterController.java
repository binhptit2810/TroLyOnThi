package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.courses.dto.ChapterLectureResponse;
import com.cohortprep.trolyonthi.courses.dto.ChapterResponse;
import com.cohortprep.trolyonthi.courses.dto.CreateChapterRequest;
import com.cohortprep.trolyonthi.courses.dto.ImportLectureImageRequest;
import com.cohortprep.trolyonthi.courses.dto.LectureDocumentExtractionResponse;
import com.cohortprep.trolyonthi.courses.dto.LectureImageResponse;
import com.cohortprep.trolyonthi.courses.dto.RenameChapterRequest;
import com.cohortprep.trolyonthi.courses.dto.UpdateChapterLectureRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/courses/{courseId}/chapters")
public class ChapterController {

    private final ChapterService chapterService;
    private final LectureImageService lectureImageService;
    private final LectureDocumentExtractorService documentExtractorService;

    public ChapterController(
            ChapterService chapterService,
            LectureImageService lectureImageService,
            LectureDocumentExtractorService documentExtractorService
    ) {
        this.chapterService = chapterService;
        this.lectureImageService = lectureImageService;
        this.documentExtractorService = documentExtractorService;
    }

    @GetMapping
    public List<ChapterResponse> listChapters(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId
    ) {
        return chapterService.listChapters(principal.getId(), courseId);
    }

    @PostMapping
    public ResponseEntity<ChapterResponse> createChapter(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId,
            @Valid @RequestBody CreateChapterRequest request
    ) {
        ChapterResponse created = chapterService.createChapter(principal.getId(), courseId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{chapterId}")
    public ChapterResponse renameChapter(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId,
            @PathVariable Long chapterId,
            @Valid @RequestBody RenameChapterRequest request
    ) {
        return chapterService.renameChapter(principal.getId(), courseId, chapterId, request);
    }

    @GetMapping("/{chapterId}/lecture")
    public ChapterLectureResponse getChapterLecture(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId,
            @PathVariable Long chapterId
    ) {
        return chapterService.getChapterLecture(principal.getId(), courseId, chapterId);
    }

    @PutMapping("/{chapterId}/lecture")
    public ChapterLectureResponse updateChapterLecture(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId,
            @PathVariable Long chapterId,
            @Valid @RequestBody UpdateChapterLectureRequest request
    ) {
        return chapterService.updateChapterLecture(principal.getId(), courseId, chapterId, request);
    }

    @PostMapping(value = "/{chapterId}/lecture/extract-document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public LectureDocumentExtractionResponse extractLectureDocument(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId,
            @PathVariable Long chapterId,
            @RequestParam("file") MultipartFile file
    ) {
        return documentExtractorService.extractDocument(principal.getId(), courseId, chapterId, file);
    }

    @PostMapping(value = "/{chapterId}/lecture/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<LectureImageResponse> uploadLectureImage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId,
            @PathVariable Long chapterId,
            @RequestParam("file") MultipartFile file
    ) {
        LectureImageResponse uploaded = lectureImageService.uploadImage(
                principal.getId(),
                courseId,
                chapterId,
                file
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(uploaded);
    }

    @PostMapping("/{chapterId}/lecture/images/from-url")
    public ResponseEntity<LectureImageResponse> importLectureImageFromUrl(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId,
            @PathVariable Long chapterId,
            @Valid @RequestBody ImportLectureImageRequest request
    ) {
        LectureImageResponse imported = lectureImageService.importImageFromUrl(
                principal.getId(),
                courseId,
                chapterId,
                request.url()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(imported);
    }

    @GetMapping("/{chapterId}/lecture/images/{imageId}")
    public ResponseEntity<byte[]> getLectureImage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId,
            @PathVariable Long chapterId,
            @PathVariable Long imageId
    ) {
        LectureImage image = lectureImageService.getOwnedImage(principal.getId(), courseId, chapterId, imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate())
                .body(image.getImageData());
    }

    @DeleteMapping("/{chapterId}")
    public ResponseEntity<Void> deleteChapter(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long courseId,
            @PathVariable Long chapterId
    ) {
        chapterService.deleteChapter(principal.getId(), courseId, chapterId);
        return ResponseEntity.noContent().build();
    }
}
