package com.cohortprep.trolyonthi.auth.oauth;

import com.cohortprep.trolyonthi.common.UnauthorizedException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
public class HttpGoogleTokenExchanger implements GoogleTokenExchanger {

    private static final Logger log = LoggerFactory.getLogger(HttpGoogleTokenExchanger.class);

    private final GoogleOAuthProperties properties;
    private final RestClient restClient;

    public HttpGoogleTokenExchanger(GoogleOAuthProperties properties, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.restClient = restClientBuilder.build();
    }

    @Override
    public String exchangeCodeForIdToken(String authorizationCode, String codeVerifier, String redirectUri) {
        if (!properties.isAuthorizationCodeConfigured()) {
            throw new UnauthorizedException(
                    "GOOGLE_NOT_CONFIGURED",
                    "Đăng nhập Google chưa được cấu hình đầy đủ trên máy chủ."
            );
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", authorizationCode);
        form.add("client_id", properties.getClientId().trim());
        form.add("client_secret", properties.getClientSecret().trim());
        form.add("redirect_uri", redirectUri);
        form.add("code_verifier", codeVerifier);

        try {
            Map<String, Object> body = restClient.post()
                    .uri(properties.getTokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });

            Object idTokenObj = body != null ? body.get("id_token") : null;
            if (!(idTokenObj instanceof String idToken) || !StringUtils.hasText(idToken)) {
                log.warn("Google token endpoint response did not include an id_token");
                throw new UnauthorizedException(
                        "GOOGLE_TOKEN_EXCHANGE_FAILED",
                        "Không nhận được mã định danh từ Google. Vui lòng thử lại."
                );
            }
            return idToken;
        } catch (RestClientResponseException ex) {
            log.warn("Google token exchange rejected with HTTP status {}", ex.getStatusCode().value());
            throw new UnauthorizedException(
                    "GOOGLE_TOKEN_EXCHANGE_FAILED",
                    "Không thể hoàn tất xác thực với Google. Vui lòng thử đăng nhập lại."
            );
        } catch (RestClientException ex) {
            log.error("Network failure while contacting Google token endpoint");
            throw new UnauthorizedException(
                    "GOOGLE_TOKEN_EXCHANGE_FAILED",
                    "Không thể kết nối tới máy chủ xác thực Google. Vui lòng thử lại sau."
            );
        }
    }
}
