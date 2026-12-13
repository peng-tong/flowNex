package com.flownex.auth.domain;

public record AuthRole(
        long id,
        String code,
        String name
) {
}
