package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/v1/admin/bank", "/api/v1/cohorts/{cohortId}/bank"})
public class BankModerationController {
    private final BankModerationService service;

    BankModerationController(BankModerationService service) {
        this.service = service;
    }

    @GetMapping("/review")
    public ModerationDto.Queue reviewQueue(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable(required = false) Long cohortId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "PENDING") String status, @RequestParam(defaultValue = "") String search) {
        return service.reviewQueue(user, cohortId, page, status, search);
    }

    @PostMapping("/review/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void review(@AuthenticationPrincipal UserPrincipal user, @PathVariable(required = false) Long cohortId,
                       @PathVariable Long id,
                       @Valid @RequestBody ModerationDto.Review data) {
        service.review(user, cohortId, id, data);
    }

    @GetMapping("/reports")
    public ModerationDto.Queue reports(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable(required = false) Long cohortId, @RequestParam(defaultValue = "0") int page) {
        return service.reportQueue(user, cohortId, page);
    }

    @GetMapping("/reports/history")
    public ModerationDto.History history(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable(required = false) Long cohortId, @RequestParam(defaultValue = "0") int page) {
        return service.history(user, cohortId, page);
    }

    @PostMapping("/reports/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resolve(@AuthenticationPrincipal UserPrincipal user, @PathVariable(required = false) Long cohortId,
                        @PathVariable Long id,
                        @Valid @RequestBody ModerationDto.Resolve data) {
        service.resolve(user, cohortId, id, data);
    }
}
