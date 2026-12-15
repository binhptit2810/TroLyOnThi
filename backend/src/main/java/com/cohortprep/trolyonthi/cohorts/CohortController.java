package com.cohortprep.trolyonthi.cohorts;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.cohorts.dto.CohortSummaryResponse;
import com.cohortprep.trolyonthi.cohorts.dto.CreateCohortRequest;
import com.cohortprep.trolyonthi.cohorts.dto.JoinCohortRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cohorts")
public class CohortController {

    private final CohortService cohortService;

    public CohortController(CohortService cohortService) {
        this.cohortService = cohortService;
    }

    @GetMapping
    public List<CohortSummaryResponse> listMyCohorts(@AuthenticationPrincipal UserPrincipal principal) {
        return cohortService.listMyCohorts(principal.getId());
    }

    @PostMapping
    public ResponseEntity<CohortSummaryResponse> createCohort(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateCohortRequest request
    ) {
        CohortSummaryResponse created = cohortService.createCohort(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/join")
    public CohortSummaryResponse joinCohort(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody JoinCohortRequest request
    ) {
        return cohortService.joinCohort(principal.getId(), request);
    }

    @DeleteMapping("/{cohortId}/leave")
    public ResponseEntity<Void> leaveCohort(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long cohortId
    ) {
        cohortService.leaveCohort(principal.getId(), cohortId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{cohortId}")
    public ResponseEntity<Void> deleteCohort(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long cohortId
    ) {
        cohortService.deleteCohort(principal.getId(), cohortId);
        return ResponseEntity.noContent().build();
    }
}
