package com.flownex.auth.domain;

import java.util.List;

public final class RolePermissionViews {

    private RolePermissionViews() {
    }

    public record PermissionDefinition(
            String code,
            String description
    ) {
    }

    public record PermissionView(
            String code,
            String description,
            boolean granted
    ) {
    }

    public record RolePermissionView(
            String roleCode,
            String roleName,
            List<PermissionView> permissions
    ) {
    }
}
