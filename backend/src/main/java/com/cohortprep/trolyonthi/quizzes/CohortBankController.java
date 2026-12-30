package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cohorts/{cohortId}/bank")
public class CohortBankController {
    private final CohortBankService bank;

    CohortBankController(CohortBankService bank) {
        this.bank = bank;
    }

    @GetMapping
    public BankDto.Bank list(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long cohortId,
                             @RequestParam(defaultValue = "") String chapter) {
        return bank.list(user.getId(), cohortId, chapter);
    }

    @PostMapping("/sets/{key}")
    public QuizDto.Summary open(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long cohortId,
                                @PathVariable String key) {
        return bank.open(user.getId(), cohortId, key);
    }

    @GetMapping("/contributions")
    public List<BankDto.Receipt> mine(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long cohortId) {
        return bank.mine(user.getId(), cohortId);
    }

    @PostMapping("/contributions")
    @ResponseStatus(HttpStatus.CREATED)
    public BankDto.Receipt contribute(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long cohortId,
                                      @Valid @RequestBody BankDto.Contribution data) {
        return bank.contribute(user.getId(), cohortId, data);
    }

    @PutMapping("/contributions/{id}")
    public BankDto.Receipt revise(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long cohortId,
                                  @PathVariable Long id, @Valid @RequestBody BankDto.Revision data) {
        return bank.revise(user.getId(), cohortId, id, data);
    }

    @PostMapping("/quizzes/{quizId}/questions/{index}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public void report(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long cohortId,
                       @PathVariable Long quizId, @PathVariable int index, @Valid @RequestBody BankDto.Report data) {
        bank.report(user.getId(), cohortId, quizId, index, data);
    }
}
