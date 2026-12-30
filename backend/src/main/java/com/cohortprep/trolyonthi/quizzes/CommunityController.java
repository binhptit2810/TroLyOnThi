package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/community")
public class CommunityController {
    private final CommunityService community;
    private final CohortBankService bank;

    CommunityController(CommunityService community, CohortBankService bank) {
        this.community = community;
        this.bank = bank;
    }

    @GetMapping("/sets")
    public CommunityDto.Catalogue catalogue(@RequestParam(defaultValue = "") String search,
                                             @RequestParam(defaultValue = "0") int page) {
        return community.catalogue(search, page);
    }

    @GetMapping("/sets/{id}")
    public List<QuizDto.Question> preview(@PathVariable Long id) {
        return community.preview(id);
    }

    @PostMapping("/sets/{id}/open")
    public QuizDto.Summary open(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return community.open(user.getId(), id);
    }

    @GetMapping("/submissions")
    public List<CommunityDto.Submission> mine(@AuthenticationPrincipal UserPrincipal user) {
        return community.mine(user.getId());
    }

    @PostMapping("/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    public CommunityDto.Submission share(@AuthenticationPrincipal UserPrincipal user,
                                         @Valid @RequestBody CommunityDto.Share data) {
        return community.share(user.getId(), data);
    }

    @DeleteMapping("/submissions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        community.withdraw(user.getId(), id);
    }

    @PutMapping("/submissions/{id}")
    public CommunityDto.Submission revise(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                          @Valid @RequestBody CommunityDto.Revision data) {
        return community.revise(user.getId(), id, data);
    }

    @PostMapping("/quizzes/{quizId}/questions/{index}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public void report(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long quizId, @PathVariable int index,
                       @Valid @RequestBody BankDto.Report data) {
        bank.report(user.getId(), null, quizId, index, data);
    }
}
