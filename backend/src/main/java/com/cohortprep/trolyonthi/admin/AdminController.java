package com.cohortprep.trolyonthi.admin;

import com.cohortprep.trolyonthi.admin.dto.AdminOverviewResponse;
import com.cohortprep.trolyonthi.admin.dto.AdminUserSummaryResponse;
import com.cohortprep.trolyonthi.admin.dto.UpdateUserStatusRequest;
import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.users.UserRole;
import com.cohortprep.trolyonthi.users.UserStatus;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AdminService adminService;

    private final AdminAudit audit;

    public AdminController(AdminService adminService, AdminAudit audit) {
        this.audit = audit;
        this.adminService = adminService;
    }

    @GetMapping("/audit")
    public List<AdminAudit.Entry> audit(@RequestParam(required = false) Long before) {
        return audit.recent(before == null ? Long.MAX_VALUE : before);
    }

    @GetMapping("/overview")
    public AdminOverviewResponse getOverview() {
        return adminService.getOverview();
    }

    @GetMapping("/users")
    public List<AdminUserSummaryResponse> listUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UserStatus status
    ) {
        return adminService.listUsers(search, role, status);
    }

    @PatchMapping("/users/{userId}/status")
    public AdminUserSummaryResponse updateUserStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long userId,
            @Valid @RequestBody UpdateUserStatusRequest request
    ) {
        return adminService.updateUserStatus(principal.getId(), userId, request.status(), request.lockReason());
    }
}
