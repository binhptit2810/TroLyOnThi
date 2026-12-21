package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/quizzes")
public class QuizController {
    private final QuizService service;

    public QuizController(QuizService service) {
        this.service = service;
    }

    @GetMapping("/models")
    public List<QuizDto.Model> models() {
        return service.models();
    }

    @GetMapping("/source")
    public Map<String, String> source(@AuthenticationPrincipal UserPrincipal user,
                                     @RequestParam Long courseId, @RequestParam Long chapterId) {
        return Map.of("text", service.source(user.getId(), courseId, chapterId));
    }

    @PostMapping("/generate")
    public QuizDto.Draft generate(@AuthenticationPrincipal UserPrincipal user,
                                  @Valid @RequestBody QuizDto.Generate data) {
        return service.generate(user.getId(), data);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QuizDto.Summary save(@AuthenticationPrincipal UserPrincipal user,
                                @Valid @RequestBody QuizDto.Save data) {
        return service.save(user.getId(), data);
    }

    @GetMapping
    public List<QuizDto.Summary> list(@AuthenticationPrincipal UserPrincipal user) {
        return service.list(user.getId());
    }

    @GetMapping("/{id}")
    public QuizDto.Detail detail(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return service.detail(user.getId(), id);
    }
}
