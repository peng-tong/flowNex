package com.flownex.auth.api;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public final class RolePermissionDtos {

    private RolePermissionDtos() {
    }

    public record UpdateRolePermissionsRequest(
            @NotNull
            List<String> permissionCodes
    ) {
    }
}
