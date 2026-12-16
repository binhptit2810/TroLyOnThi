package com.cohortprep.trolyonthi.auth.oauth.dto;

public record OAuthProvidersResponse(
        boolean googleEnabled,
        String googleAuthorizeUrl,
        String googleLinkUrl
) {
}
