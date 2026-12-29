package com.cohortprep.trolyonthi.progress;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StudyStreakController {
    private final StudyStreakService service;

    StudyStreakController(StudyStreakService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/study-streak")
    StudyStreakService.Streak get(@AuthenticationPrincipal UserPrincipal user) {
        return service.get(user.getId());
    }
}
