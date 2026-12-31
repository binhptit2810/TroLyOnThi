package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.common.EmailDeliveryException;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.HtmlUtils;

@Service
public class BrevoEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(BrevoEmailSender.class);

    private final BrevoProperties properties;
    private final RestClient restClient;

    public BrevoEmailSender(BrevoProperties properties, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.restClient = restClientBuilder.build();
    }

    @Override
    public void sendOtpEmail(
            String toEmail,
            String displayName,
            String otpCode,
            OtpPurpose purpose,
            int expiryMinutes
    ) {
        String safeName = StringUtils.hasText(displayName) ? displayName.trim() : "bạn";

        if (!properties.isEnabled()) {
            log.info(
                    "[DEV-OTP] Brevo chưa kích hoạt (BREVO_ENABLED=false) | purpose={} | to={} | otp={} | ttl={}m",
                    purpose,
                    toEmail,
                    otpCode,
                    expiryMinutes
            );
            return;
        }

        if (!StringUtils.hasText(properties.getApiKey()) || !StringUtils.hasText(properties.getSenderEmail())) {
            log.error(
                    "Brevo is enabled, but BREVO_API_KEY or BREVO_SENDER_EMAIL is missing. Cannot send {} email to {}",
                    purpose,
                    toEmail
            );
            throw new EmailDeliveryException(
                    "EMAIL_CONFIG_INVALID",
                    "Dịch vụ gửi email Brevo chưa được cấu hình đầy đủ (thiếu API key hoặc email người gửi)."
            );
        }

        String subject = buildSubject(purpose);
        String htmlContent = buildHtmlBody(safeName, otpCode, purpose, expiryMinutes);
        String textContent = buildTextBody(safeName, otpCode, purpose, expiryMinutes);

        Map<String, Object> payload = Map.of(
                "sender", Map.of(
                        "name", StringUtils.hasText(properties.getSenderName())
                                ? properties.getSenderName().trim()
                                : "Trợ lý ôn thi",
                        "email", properties.getSenderEmail().trim()
                ),
                "to", List.of(Map.of(
                        "email", toEmail,
                        "name", safeName
                )),
                "subject", subject,
                "htmlContent", htmlContent,
                "textContent", textContent
        );

        try {
            restClient.post()
                    .uri(properties.getApiUrl())
                    .header("api-key", properties.getApiKey().trim())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Sent {} OTP email via Brevo to {}", purpose, toEmail);
        } catch (RestClientResponseException ex) {
            log.error(
                    "Brevo API rejected {} email to {} (status={}): {}",
                    purpose,
                    toEmail,
                    ex.getStatusCode().value(),
                    ex.getResponseBodyAsString()
            );
            throw new EmailDeliveryException(
                    "EMAIL_SEND_FAILED",
                    "Không thể gửi mã xác thực qua Brevo lúc này. Vui lòng kiểm tra lại email hoặc thử lại sau.",
                    ex
            );
        } catch (RestClientException ex) {
            log.error("Failed to connect to Brevo API while sending {} email to {}", purpose, toEmail, ex);
            throw new EmailDeliveryException(
                    "EMAIL_SEND_FAILED",
                    "Không thể kết nối tới dịch vụ gửi email Brevo. Vui lòng thử lại sau ít phút.",
                    ex
            );
        }
    }

    private String buildSubject(OtpPurpose purpose) {
        return switch (purpose) {
            case VERIFY_EMAIL -> "[Trợ lý ôn thi] Mã OTP xác thực tài khoản của bạn";
            case RESET_PASSWORD -> "[Trợ lý ôn thi] Mã OTP đặt lại mật khẩu";
            case DELETE_ACCOUNT -> "Xác nhận xóa vĩnh viễn tài khoản Trợ lý ôn thi";
            case SET_PASSWORD -> "[Trợ lý ôn thi] Mã OTP xác nhận thiết lập mật khẩu";
        };
    }

    private String buildTextBody(String displayName, String otpCode, OtpPurpose purpose, int expiryMinutes) {
        String actionText = switch (purpose) {
            case VERIFY_EMAIL -> "xác thực địa chỉ email và kích hoạt tài khoản Trợ lý ôn thi";
            case RESET_PASSWORD -> "đặt lại mật khẩu tài khoản Trợ lý ôn thi";
            case DELETE_ACCOUNT -> "Xác nhận xóa vĩnh viễn tài khoản Trợ lý ôn thi";
            case SET_PASSWORD -> "xác minh quyền sở hữu và thiết lập mật khẩu đăng nhập cho tài khoản Trợ lý ôn thi";
        };
        return """
                Xin chào %s,

                Mã xác thực OTP để %s của bạn là: %s

                Mã này có hiệu lực trong %d phút và chỉ sử dụng được một lần.
                Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email và không chia sẻ mã cho bất kỳ ai.

                Trân trọng,
                Đội ngũ Trợ lý ôn thi
                """.formatted(displayName, actionText, otpCode, expiryMinutes);
    }

    private String buildHtmlBody(String displayName, String otpCode, OtpPurpose purpose, int expiryMinutes) {
        String escapedName = HtmlUtils.htmlEscape(displayName);
        String heading = switch (purpose) {
            case VERIFY_EMAIL -> "Xác thực địa chỉ email";
            case RESET_PASSWORD -> "Đặt lại mật khẩu tài khoản";
            case DELETE_ACCOUNT -> "Xác nhận xóa vĩnh viễn tài khoản Trợ lý ôn thi";
            case SET_PASSWORD -> "Xác nhận thiết lập mật khẩu";
        };
        String intro = switch (purpose) {
            case VERIFY_EMAIL -> "Cảm ơn bạn đã đăng ký tài khoản tại <strong>Trợ lý ôn thi</strong>. Vui lòng nhập mã OTP 6 chữ số bên dưới để kích hoạt tài khoản:";
            case RESET_PASSWORD -> "Chúng tôi đã nhận được yêu cầu đặt lại mật khẩu cho tài khoản <strong>Trợ lý ôn thi</strong> của bạn. Hãy nhập mã OTP 6 chữ số bên dưới để tiếp tục:";
            case DELETE_ACCOUNT -> "Xác nhận xóa vĩnh viễn tài khoản Trợ lý ôn thi";
            case SET_PASSWORD -> "Bạn đang yêu cầu thiết lập mật khẩu đăng nhập cho tài khoản <strong>Trợ lý ôn thi</strong> đã liên kết Google. Nhập mã OTP 6 chữ số bên dưới để xác nhận:";
        };

        return """
                <!DOCTYPE html>
                <html lang="vi">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                </head>
                <body style="margin:0;padding:24px;background-color:#F8FAFC;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#0F172A;">
                  <div style="max-width:520px;margin:0 auto;background:#FFFFFF;border:1px solid #E2E8F0;border-radius:16px;overflow:hidden;">
                    <div style="background:#2563EB;padding:20px 28px;color:#FFFFFF;">
                      <div style="font-size:18px;font-weight:700;letter-spacing:-0.01em;">Trợ lý ôn thi</div>
                      <div style="font-size:13px;opacity:0.9;margin-top:4px;">Nền tảng ôn thi theo lớp học phần</div>
                    </div>
                    <div style="padding:28px;">
                      <h1 style="margin:0 0 12px;font-size:20px;line-height:28px;color:#0F172A;">%s</h1>
                      <p style="margin:0 0 12px;font-size:14px;line-height:22px;color:#334155;">Xin chào <strong>%s</strong>,</p>
                      <p style="margin:0 0 22px;font-size:14px;line-height:22px;color:#334155;">%s</p>
                      <div style="background:#EFF6FF;border:1px dashed #93C5FD;border-radius:12px;padding:18px;text-align:center;margin:0 0 22px;">
                        <div style="font-size:12px;text-transform:uppercase;letter-spacing:0.08em;color:#1D4ED8;font-weight:600;margin-bottom:6px;">Mã xác thực OTP</div>
                        <div style="font-size:32px;font-weight:800;letter-spacing:10px;color:#1E3A8A;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;">%s</div>
                      </div>
                      <p style="margin:0 0 10px;font-size:13px;line-height:20px;color:#475569;">
                        • Mã OTP có hiệu lực trong <strong>%d phút</strong> và chỉ dùng được một lần.
                      </p>
                      <p style="margin:0;font-size:13px;line-height:20px;color:#64748B;">
                        Nếu bạn không thực hiện yêu cầu này, hãy bỏ qua email và tuyệt đối không chia sẻ mã cho bất kỳ ai.
                      </p>
                    </div>
                  </div>
                </body>
                </html>
                """.formatted(heading, escapedName, intro, otpCode, expiryMinutes);
    }
}
