package com.cohortprep.trolyonthi.auth.oauth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

@Configuration
public class GoogleOAuthConfig {

    @Bean("googleIdTokenJwtDecoder")
    public JwtDecoder googleIdTokenJwtDecoder(GoogleOAuthProperties properties) {
        return NimbusJwtDecoder.withJwkSetUri(properties.getJwksUri()).build();
    }
}
