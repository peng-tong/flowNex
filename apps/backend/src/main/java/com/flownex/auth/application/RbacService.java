package com.flownex.auth.application;

import com.flownex.auth.domain.AuthRole;
import com.flownex.auth.domain.RbacViews.ResourceRow;
import com.flownex.auth.domain.RbacViews.ResourceView;
import com.flownex.auth.domain.RbacViews.RoleResourceView;
import com.flownex.auth.domain.RbacViews.RoleView;
import com.flownex.auth.infrastructure.RbacMapper;
import com.flownex.shared.api.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class RbacService {

    static final String ADMIN_ROLE = "ADMIN";
    static final String SYSTEM_MANAGE = "system:manage";
    private static final Pattern ROLE_CODE = Pattern.compile("^[A-Z][A-Z0-9_]{2,31}$");

    private final RbacMapper mapper;

    public RbacService(RbacMapper mapper) {
        this.mapper = mapper;
    }

    public List<ResourceView> resources() {
        return mapper.findResources().stream()
                .map(row -> toView(row, false))
                .toList();
    }

    public List<RoleView> roles() {
        return mapper.findRoleViews();
    }

    public RoleResourceView roleResources(String roleCode) {
        AuthRole role = requireRole(roleCode);
        return buildView(role);
    }

    @Transactional
    public RoleView createRole(String rawCode, String rawName, long actorId) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.ROOT);
        if (!ROLE_CODE.matcher(code).matches()) {
            throw BusinessException.badRequest(
                    "ROLE_CODE_INVALID",
                    "Role code must be 3-32 characters: uppercase letters, digits or underscore"
            );
        }
        if (mapper.roleCodeExists(code)) {
            throw BusinessException.conflict("ROLE_CODE_EXISTS", "Role code already exists");
        }
        mapper.insertRole(code, requireName(rawName), actorId);
        return mapper.findRoleViews().stream()
                .filter(role -> role.code().equals(code))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public RoleView renameRole(String roleCode, String rawName, long actorId) {
        AuthRole role = requireRole(roleCode);
        mapper.renameRole(role.code(), requireName(rawName), actorId);
        return mapper.findRoleViews().stream()
                .filter(candidate -> candidate.code().equals(role.code()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public void deleteRole(String roleCode) {
        AuthRole role = requireRole(roleCode);
        if (ADMIN_ROLE.equals(role.code())) {
            throw BusinessException.conflict(
                    "ROLE_BUILTIN_PROTECTED",
                    "The administrator role cannot be deleted"
            );
        }
        if (mapper.countRoleUsers(role.code()) > 0) {
            throw BusinessException.conflict(
                    "ROLE_IN_USE",
                    "Role is still assigned to users"
            );
        }
        mapper.deleteRoleResourcesByCode(role.code());
        mapper.deleteRole(role.code());
    }

    /**
     * Grants are read from the database on every authorization check, so a rewrite
     * takes effect for already signed-in users on their next request.
     */
    @Transactional
    public RoleResourceView updateRoleResources(
            String roleCode,
            List<String> requestedCodes,
            long actorId
    ) {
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
        for (ResourceRow row : mapper.findResources()) {
            known.add(row.code());
        }
        List<String> unknown = codes.stream().filter(code -> !known.contains(code)).toList();
        if (!unknown.isEmpty()) {
            throw BusinessException.badRequest(
                    "RESOURCE_UNKNOWN",
                    "Unknown resource codes: " + String.join(", ", unknown)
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
            mapper.insertRoleResource(role.id(), code, actorId);
        }
        return buildView(role);
    }

    private RoleResourceView buildView(AuthRole role) {
        Set<String> granted = new HashSet<>(mapper.findGrantedCodes(role.id()));
        List<ResourceView> resources = mapper.findResources().stream()
                .map(row -> toView(row, granted.contains(row.code())))
                .toList();
        return new RoleResourceView(role.code(), role.name(), resources);
    }

    private ResourceView toView(ResourceRow row, boolean granted) {
        return new ResourceView(
                row.code(),
                row.name(),
                row.description(),
                row.type(),
                row.parentCode(),
                row.routePath(),
                row.sortNo(),
                granted
        );
    }

    private String requireName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty() || name.length() > 100) {
            throw BusinessException.badRequest(
                    "ROLE_NAME_INVALID",
                    "Role name must be between 1 and 100 characters"
            );
        }
        return name;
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
