package com.cohortprep.trolyonthi.auth;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.util.StringUtils;

@Configuration(proxyBeanMethods = false)
@Profile({"prod", "production"})
public class ProductionSecurity {
    public ProductionSecurity(EmailVerificationProperties verification, BrevoProperties sender) {
        if (!verification.isRequired() || !sender.isEnabled() || !StringUtils.hasText(sender.getApiKey())
                || !StringUtils.hasText(sender.getSenderEmail())) {
            throw new IllegalStateException("Production requires verified email and a configured Brevo sender");
        }
    }
}
