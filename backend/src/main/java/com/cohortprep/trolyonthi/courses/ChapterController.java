package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.courses.dto.ChapterResponse;
import com.cohortprep.trolyonthi.courses.dto.CreateChapterRequest;
import com.cohortprep.trolyonthi.courses.dto.RenameChapterRequest;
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
@RequestMapping("/api/v1/courses/{courseId}/chapters")
public class ChapterController {

    private final ChapterService chapterService;

    public ChapterController(ChapterService chapterService) {
        this.chapterService = chapterService;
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
