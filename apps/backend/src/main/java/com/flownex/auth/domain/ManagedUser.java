package com.flownex.auth.domain;

public record ManagedUser(
        long id,
        String username,
        String displayName,
        String status
) {
}
