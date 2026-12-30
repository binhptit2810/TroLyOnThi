package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/quizzes")
public class AttemptController {
    private final AttemptService service;

    public AttemptController(AttemptService service) {
        this.service = service;
    }

    @GetMapping("/{quizId}/practice")
    public AttemptDto.Practice practice(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long quizId) {
        return service.practice(user.getId(), quizId);
    }

    @PutMapping("/{quizId}/practice")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void saveDraft(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long quizId,
                          @Valid @RequestBody AttemptDto.Draft data) {
        service.saveDraft(user.getId(), quizId, data);
    }

    @PostMapping("/{quizId}/attempts")
    public AttemptDto.Summary submit(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long quizId,
                                     @Valid @RequestBody AttemptDto.Submit data) {
        return service.submit(user.getId(), quizId, data);
    }

    @GetMapping("/attempts")
    public List<AttemptDto.Summary> history(@AuthenticationPrincipal UserPrincipal user) {
        return service.history(user.getId());
    }

    @GetMapping("/attempts/{id}")
    public AttemptDto.Result result(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return service.result(user.getId(), id);
    }
}
