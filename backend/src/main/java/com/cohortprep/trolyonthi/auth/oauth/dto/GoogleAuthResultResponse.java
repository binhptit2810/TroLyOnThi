package com.cohortprep.trolyonthi.auth.oauth.dto;

import com.cohortprep.trolyonthi.users.UserProfileResponse;
import java.time.Instant;

public record GoogleAuthResultResponse(
        String status,
        UserProfileResponse user,
        String linkToken,
        String email,
        boolean targetEmailVerified,
        Instant linkExpiresAt,
        String message
) {
    public static GoogleAuthResultResponse authenticated(UserProfileResponse user) {
        return new GoogleAuthResultResponse(
                "AUTHENTICATED",
                user,
                null,
                user.email(),
                user.emailVerified(),
                null,
                "Đăng nhập bằng Google thành công."
        );
    }

    public static GoogleAuthResultResponse linkRequired(
            String linkToken,
            String email,
            boolean targetEmailVerified,
            Instant expiresAt
    ) {
        String message = targetEmailVerified
                ? "Email này đã có tài khoản trên hệ thống. Vui lòng nhập mật khẩu hiện tại để xác minh quyền sở hữu và liên kết với Google."
                : "Email này đã được đăng ký trước đó nhưng chưa xác thực. Để bảo vệ tài khoản khỏi nguy cơ chiếm đoạt, vui lòng nhập mật khẩu đã đăng ký để xác minh quyền sở hữu trước khi liên kết với Google.";
        return new GoogleAuthResultResponse(
                "LINK_REQUIRED",
                null,
                linkToken,
                email,
                targetEmailVerified,
                expiresAt,
                message
        );
    }
}
