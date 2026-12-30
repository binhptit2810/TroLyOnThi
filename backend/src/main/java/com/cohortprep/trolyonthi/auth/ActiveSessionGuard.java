package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.users.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ActiveSessionGuard implements WebMvcConfigurer, HandlerInterceptor {

    private final UserService users;

    public ActiveSessionGuard(UserService users) {
        this.users = users;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/v1/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // The principal is a snapshot from login. Recheck before accessing protected data.
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) return true;
        var user = users.getById(principal.getId());
        boolean disabled = user.getStatus() != com.cohortprep.trolyonthi.users.UserStatus.ACTIVE;
        if (disabled || user.getSessionVersion() != principal.getSessionVersion() || user.getRole() != principal.getRole()) {
            SecurityContextHolder.clearContext();
            var session = request.getSession(false);
            if (session != null) session.invalidate();
            if (disabled) throw new DisabledException("Account is disabled");
            throw new com.cohortprep.trolyonthi.common.UnauthorizedException(
                    "SESSION_EXPIRED", "Phiên đã hết hạn. Hãy đăng nhập lại.");
        }
        return true;
    }
}
