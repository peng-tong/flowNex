package com.flownex.auth.application;

import com.flownex.auth.domain.AuthRole;
import com.flownex.auth.domain.RolePermissionViews.PermissionDefinition;
import com.flownex.auth.domain.RolePermissionViews.PermissionView;
import com.flownex.auth.domain.RolePermissionViews.RolePermissionView;
import com.flownex.auth.infrastructure.RolePermissionMapper;
import com.flownex.shared.api.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class RolePermissionService {

    static final String ADMIN_ROLE = "ADMIN";
    static final String SYSTEM_MANAGE = "system:manage";

    private final RolePermissionMapper mapper;

    public RolePermissionService(RolePermissionMapper mapper) {
        this.mapper = mapper;
    }

    public RolePermissionView detail(String roleCode) {
        AuthRole role = requireRole(roleCode);
        return buildView(role);
    }

    /**
     * Permission lists are read from the database on every check, so a rewrite
     * takes effect for already signed-in users on their next request.
     */
    @Transactional
    public RolePermissionView update(String roleCode, List<String> requestedCodes, long actorId) {
        AuthRole role = requireRole(roleCode);
        List<String> codes = requestedCodes == null
                ? List.of()
                : requestedCodes.stream()
                        .filter(code -> code != null && !code.isBlank())
                        .map(code -> code.trim().toLowerCase(Locale.ROOT))
                        .distinct()
                        .sorted()
                        .toList();

        Set<String> known = new HashSet<>();
        for (PermissionDefinition definition : mapper.findPermissions()) {
            known.add(definition.code());
        }
        List<String> unknown = codes.stream().filter(code -> !known.contains(code)).toList();
        if (!unknown.isEmpty()) {
            throw BusinessException.badRequest(
                    "ROLE_PERMISSION_UNKNOWN",
                    "Unknown permission codes: " + String.join(", ", unknown)
            );
        }
        if (ADMIN_ROLE.equals(role.code()) && !codes.contains(SYSTEM_MANAGE)) {
            throw BusinessException.conflict(
                    "ROLE_PERMISSION_PROTECTED",
                    "The administrator role must keep system:manage"
            );
        }

        mapper.deleteByRole(role.id());
        for (String code : codes) {
            mapper.insertRolePermission(role.id(), code, actorId);
        }
        return buildView(role);
    }

    private RolePermissionView buildView(AuthRole role) {
        List<PermissionDefinition> definitions = mapper.findPermissions();
        Set<String> granted = new HashSet<>(mapper.findGrantedCodes(role.id()));
        List<PermissionView> permissions = definitions.stream()
                .map(definition -> new PermissionView(
                        definition.code(),
                        definition.description(),
                        granted.contains(definition.code())
                ))
                .toList();
        return new RolePermissionView(role.code(), role.name(), permissions);
    }

    private AuthRole requireRole(String roleCode) {
        String normalized = roleCode == null ? "" : roleCode.trim().toUpperCase(Locale.ROOT);
        return mapper.findActiveRole(normalized)
                .orElseThrow(() -> BusinessException.notFound(
                        "ROLE_NOT_FOUND",
                        "Role does not exist or is inactive"
                ));
    }
}
