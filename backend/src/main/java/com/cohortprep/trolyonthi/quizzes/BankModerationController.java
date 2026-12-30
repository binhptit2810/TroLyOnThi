package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/bank")
public class BankModerationController {
    private final BankModerationService service;

    BankModerationController(BankModerationService service) {
        this.service = service;
    }

    @GetMapping("/review")
    public ModerationDto.Queue reviewQueue(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "PENDING") String status, @RequestParam(defaultValue = "") String search) {
        return service.reviewQueue(page, status, search);
    }

    @PostMapping("/review/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void review(@AuthenticationPrincipal UserPrincipal admin, @PathVariable Long id,
                       @Valid @RequestBody ModerationDto.Review data) {
        service.review(admin, id, data);
    }

    @GetMapping("/reports")
    public ModerationDto.Queue reports(@RequestParam(defaultValue = "0") int page) {
        return service.reportQueue(page);
    }

    @GetMapping("/reports/history")
    public ModerationDto.History history(@RequestParam(defaultValue = "0") int page) {
        return service.history(page);
    }

    @PostMapping("/reports/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resolve(@AuthenticationPrincipal UserPrincipal admin, @PathVariable Long id,
                        @Valid @RequestBody ModerationDto.Resolve data) {
        service.resolve(admin, id, data);
    }
}
