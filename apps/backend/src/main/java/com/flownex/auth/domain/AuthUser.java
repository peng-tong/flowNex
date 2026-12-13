package com.flownex.auth.domain;

public record AuthUser(
        long id,
        String username,
        String passwordHash,
        String displayName,
        String status
) {

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }
}
