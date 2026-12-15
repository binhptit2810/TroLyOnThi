package com.cohortprep.trolyonthi.auth;

public interface EmailSender {

    void sendOtpEmail(
            String toEmail,
            String displayName,
            String otpCode,
            OtpPurpose purpose,
            int expiryMinutes
    );
}
