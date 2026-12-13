package com.flownex.auth.api;

import java.util.List;

public record CurrentUserResponse(
        String id,
        String username,
        String displayName,
        List<String> roles,
        List<String> permissions
) {
}
