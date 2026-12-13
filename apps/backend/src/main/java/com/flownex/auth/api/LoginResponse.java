package com.flownex.auth.api;

public record LoginResponse(
        String tokenName,
        String tokenValue,
        long expiresIn
) {
}
