package com.flownex.auth.api;

import java.util.List;

public record UserResponse(
        String id,
        String username,
        String displayName,
        String status,
        List<String> roles
) {
}
