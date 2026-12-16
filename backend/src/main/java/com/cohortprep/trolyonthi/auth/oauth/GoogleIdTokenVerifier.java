package com.cohortprep.trolyonthi.auth.oauth;

public interface GoogleIdTokenVerifier {

    GoogleIdentityClaims verify(String rawIdToken, String expectedNonce);
}
