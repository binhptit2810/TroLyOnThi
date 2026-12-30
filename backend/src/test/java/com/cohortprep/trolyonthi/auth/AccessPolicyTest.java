package com.cohortprep.trolyonthi.auth;

import com.cohortprep.trolyonthi.common.TooManyRequestsException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.assertj.core.api.Assertions.*;

class AccessPolicyTest {
    @Test void totpMatchesRfc6238At59Seconds() {
        byte[] seed = "12345678901234567890".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        assertThat(AdminFactor.totp(seed, 59 / 30)).isEqualTo("287082");
        assertThat(AdminFactor.base32(seed)).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
    }

    @Test void productionRequiresVerificationAndRealDelivery() {
        var settings = new EmailVerificationProperties();
        var sender = new BrevoProperties();
        assertThatThrownBy(() -> new ProductionSecurity(settings, sender)).isInstanceOf(IllegalStateException.class);
        sender.setEnabled(true);
        sender.setApiKey("test");
        sender.setSenderEmail("sender@example.test");
        settings.setRequired(false);
        assertThatThrownBy(() -> new ProductionSecurity(settings, sender)).isInstanceOf(IllegalStateException.class);
        settings.setRequired(true);
        new ProductionSecurity(settings, sender);
    }

    @Test void otpSendAndVerificationBothLimitMailboxAcrossIpsAndIpAcrossMailboxes() {
        var limiter = new AuthRateLimiter(new RateLimitProperties());
        for (boolean send : new boolean[]{true, false}) {
            var request = new MockHttpServletRequest();
            for (int i = 0; i < (send ? 3 : 6); i++) {
                request.setRemoteAddr("192.0.2." + i);
                limiter.otp(request, "User@example.test", send);
            }
            request.setRemoteAddr("192.0.2.100");
            assertThatThrownBy(() -> limiter.otp(request, " user@example.test ", send))
                    .isInstanceOf(TooManyRequestsException.class);
            limiter.reset();
            for (int i = 0; i < (send ? 20 : 30); i++) {
                request.addHeader("X-Forwarded-For", "192.0.2." + i);
                limiter.otp(request, i + "@example.test", send);
            }
            assertThatThrownBy(() -> limiter.otp(request, "another@example.test", send))
                    .isInstanceOf(TooManyRequestsException.class);
        }
    }
}
