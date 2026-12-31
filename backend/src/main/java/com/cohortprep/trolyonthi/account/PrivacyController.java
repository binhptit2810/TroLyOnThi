package com.cohortprep.trolyonthi.account;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.auth.AuthRateLimiter;
import com.cohortprep.trolyonthi.auth.dto.OtpDispatchResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import com.cohortprep.trolyonthi.users.UserRepository;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/account/privacy")
public class PrivacyController {
    private final AiConsent consent;
    private final UserRepository users;

    private final com.cohortprep.trolyonthi.courses.PersonalArchive archive;
    private final AccountRemoval removal;
    private final AuthRateLimiter limits;

    public PrivacyController(AiConsent consent, UserRepository users, AccountRemoval removal, AuthRateLimiter limits,
                             com.cohortprep.trolyonthi.courses.PersonalArchive archive) {
        this.archive = archive;
        this.removal = removal;
        this.limits = limits;
        this.consent = consent;
        this.users = users;
    }

    @GetMapping("/export")
    public void export(@AuthenticationPrincipal UserPrincipal user, HttpServletRequest request,
                       jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        limits.checkLimit(request, "privacy_archive", 3);
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition", "attachment; filename=tro-ly-on-thi.zip");
        response.setHeader("Cache-Control", "no-store");
        archive.write(user.getId(), response.getOutputStream());
    }

    @GetMapping("/owned")
    public List<AccountRemoval.Owned> owned(@AuthenticationPrincipal UserPrincipal user) {
        return removal.owned(user.getId());
    }

    @PostMapping("/cohorts/{id}/transfer")
    public void transfer(@AuthenticationPrincipal UserPrincipal user, @PathVariable long id, @RequestParam long next) {
        removal.transfer(user.getId(), id, next);
    }

    @PostMapping("/delete/otp")
    public OtpDispatchResponse code(@AuthenticationPrincipal UserPrincipal user, HttpServletRequest request) {
        limits.otp(request, user.getEmail(), true);
        return removal.sendCode(user.getId());
    }

    @PostMapping("/delete")
    public void delete(@AuthenticationPrincipal UserPrincipal user, HttpServletRequest request,
                       @RequestBody AccountRemoval.Confirmation body) {
        limits.checkLimit(request, "account_delete");
        if (body.otp() != null) limits.otp(request, user.getEmail(), false);
        removal.erase(user, body, removal.verifyCode(user, body));
    }

    @GetMapping
    public AiConsent.Settings settings(@AuthenticationPrincipal UserPrincipal principal) {
        return consent.settings(principal.getId(), users.findById(principal.getId()).orElseThrow().acceptance());
    }

    public record Grant(String provider, String version) {}

    @PostMapping("/ai")
    public void grant(@AuthenticationPrincipal UserPrincipal principal, @RequestBody Grant grant) {
        consent.remember(principal.getId(), grant.provider(), grant.version());
    }

    @DeleteMapping("/ai")
    public void revoke(@AuthenticationPrincipal UserPrincipal principal, @RequestParam String provider) {
        consent.revoke(principal.getId(), provider);
    }
}
