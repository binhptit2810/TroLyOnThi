package com.cohortprep.trolyonthi.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/passkeys")
public class AdminPasskeyController {
    private final AdminPasskeys keys;
    private final AuthRateLimiter limiter;

    public AdminPasskeyController(AdminPasskeys keys, AuthRateLimiter limiter) {
        this.keys = keys;
        this.limiter = limiter;
    }

    public record Registration(@NotBlank @Size(max=64) String code, @NotBlank @Size(max=32768) String credential) {}
    public record Removal(@NotBlank @Size(max=64) String code) {}

    @GetMapping
    public List<AdminPasskeys.Device> devices(@AuthenticationPrincipal UserPrincipal user) {
        return keys.devices(user.getId());
    }

    @PostMapping("/options")
    public AdminPasskeys.Options begin(@AuthenticationPrincipal UserPrincipal user, HttpServletRequest request) {
        limiter.checkLimit(request, "passkey_options");
        return keys.beginRegistration(user, request);
    }

    @PostMapping
    public void register(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody Registration data,
                         HttpServletRequest request) {
        limiter.adminFactor(request, user.getEmail());
        keys.register(user, data.code(), data.credential(), request);
    }

    @DeleteMapping("/{id}")
    public void remove(@AuthenticationPrincipal UserPrincipal user, @PathVariable long id,
                       @Valid @RequestBody Removal data, HttpServletRequest request) {
        limiter.adminFactor(request, user.getEmail());
        keys.remove(user, id, data.code(), request);
    }
}
