package com.cohortprep.trolyonthi.auth.oauth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties(prefix = "app.oauth.google")
public class GoogleOAuthProperties {

    private boolean enabled = false;
    private String clientId = "";
    private String clientSecret = "";
    private String redirectUri = "http://localhost:3000/api/v1/auth/oauth/google/callback";
    private String frontendBaseUrl = "http://localhost:3000";
    private String authorizationUri = "https://accounts.google.com/o/oauth2/v2/auth";
    private String tokenUri = "https://oauth2.googleapis.com/token";
    private String jwksUri = "https://www.googleapis.com/oauth2/v3/certs";
    private int linkChallengeExpiryMinutes = 10;
    private int stateExpiryMinutes = 10;

    public boolean isTokenVerificationConfigured() {
        return enabled && StringUtils.hasText(clientId);
    }

    public boolean isAuthorizationCodeConfigured() {
        return enabled && StringUtils.hasText(clientId) && StringUtils.hasText(clientSecret);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    public void setClientSecret(String clientSecret) {
        this.clientSecret = clientSecret;
    }

    public String getRedirectUri() {
        return redirectUri;
    }

    public void setRedirectUri(String redirectUri) {
        this.redirectUri = redirectUri;
    }

    public String getFrontendBaseUrl() {
        return frontendBaseUrl;
    }

    public void setFrontendBaseUrl(String frontendBaseUrl) {
        this.frontendBaseUrl = frontendBaseUrl;
    }

    public String getAuthorizationUri() {
        return authorizationUri;
    }

    public void setAuthorizationUri(String authorizationUri) {
        this.authorizationUri = authorizationUri;
    }

    public String getTokenUri() {
        return tokenUri;
    }

    public void setTokenUri(String tokenUri) {
        this.tokenUri = tokenUri;
    }

    public String getJwksUri() {
        return jwksUri;
    }

    public void setJwksUri(String jwksUri) {
        this.jwksUri = jwksUri;
    }

    public int getLinkChallengeExpiryMinutes() {
        return linkChallengeExpiryMinutes;
    }

    public void setLinkChallengeExpiryMinutes(int linkChallengeExpiryMinutes) {
        this.linkChallengeExpiryMinutes = linkChallengeExpiryMinutes;
    }

    public int getStateExpiryMinutes() {
        return stateExpiryMinutes;
    }

    public void setStateExpiryMinutes(int stateExpiryMinutes) {
        this.stateExpiryMinutes = stateExpiryMinutes;
    }
}
