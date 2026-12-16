package com.cohortprep.trolyonthi.auth.oauth;

public interface GoogleTokenExchanger {

    String exchangeCodeForIdToken(String authorizationCode, String codeVerifier, String redirectUri);
}
