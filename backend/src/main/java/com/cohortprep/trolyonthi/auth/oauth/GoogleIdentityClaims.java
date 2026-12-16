package com.cohortprep.trolyonthi.auth.oauth;

public record GoogleIdentityClaims(
        String sub,
        String email,
        boolean emailVerified,
        String name,
        String picture,
        String nonce
) {
}
