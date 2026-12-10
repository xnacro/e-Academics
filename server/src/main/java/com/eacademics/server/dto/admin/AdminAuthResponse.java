package com.eacademics.server.dto.admin;

/**
 * Access token envelope returned after Admin Console authentication.
 */
public record AdminAuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        AdminCallerResponse admin) {
}
