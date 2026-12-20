package com.flownex.auth.domain;

import java.util.List;

public final class RbacViews {

    private RbacViews() {
    }

    public record ResourceRow(
            String code,
            String name,
            String description,
            String type,
            String parentCode,
            String routePath,
            int sortNo
    ) {
    }

    public record ResourceView(
            String code,
            String name,
            String description,
            String type,
            String parentCode,
            String routePath,
            int sortNo,
            boolean granted
    ) {
    }

    public record RoleView(
            String id,
            String code,
            String name,
            long userCount,
            long resourceCount
    ) {
    }

    public record RoleResourceView(
            String roleCode,
            String roleName,
            List<ResourceView> resources
    ) {
    }
}
