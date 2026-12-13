package com.flownex.auth.application;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.auth.api.CreateUserRequest;
import com.flownex.auth.api.RoleResponse;
import com.flownex.auth.api.UpdateUserRequest;
import com.flownex.auth.api.UserPageResponse;
import com.flownex.auth.api.UserResponse;
import com.flownex.auth.domain.AuthRole;
import com.flownex.auth.domain.ManagedUser;
import com.flownex.auth.infrastructure.UserManagementMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

@Service
public class UserManagementService {

    private final UserManagementMapper mapper;
    private final PasswordEncoder passwordEncoder;

    public UserManagementService(
            UserManagementMapper mapper,
            PasswordEncoder passwordEncoder
    ) {
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
    }

    public UserPageResponse listUsers(
            String keyword,
            String status,
            int page,
            int pageSize
    ) {
        String normalizedKeyword = keyword == null ? "" : keyword.trim();
        String normalizedStatus = normalizeOptionalStatus(status);
        int offset = (page - 1) * pageSize;
        List<UserResponse> users = mapper.findPage(
                        normalizedKeyword,
                        normalizedStatus,
                        pageSize,
                        offset
                )
                .stream()
                .map(this::toResponse)
                .toList();
        return new UserPageResponse(
                users,
                mapper.count(normalizedKeyword, normalizedStatus),
                page,
                pageSize
        );
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request, long actorId) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        if (mapper.countByUsername(username) > 0) {
            throw AuthBusinessException.duplicateUsername();
        }

        List<AuthRole> roles = validateRoles(request.roleCodes());
        try {
            mapper.insertUser(
                    username,
                    passwordEncoder.encode(request.password()),
                    request.displayName().trim(),
                    actorId
            );
        } catch (DataIntegrityViolationException exception) {
            throw AuthBusinessException.duplicateUsername();
        }

        ManagedUser user = mapper.findByUsername(username)
                .orElseThrow(AuthBusinessException::userNotFound);
        replaceRoles(user.id(), roles, actorId);
        return toResponse(user);
    }

    @Transactional
    public UserResponse updateUser(long id, UpdateUserRequest request, long actorId) {
        ManagedUser existing = mapper.findById(id)
                .orElseThrow(AuthBusinessException::userNotFound);
        String status = request.status().trim().toUpperCase(Locale.ROOT);
        validateStatus(status);
        List<AuthRole> roles = validateRoles(request.roleCodes());
        Set<String> nextRoleCodes = roleCodes(roles);
        Set<String> previousRoleCodes = new LinkedHashSet<>(mapper.findRoleCodes(id));

        boolean removesAdmin = previousRoleCodes.contains("ADMIN")
                && (!nextRoleCodes.contains("ADMIN") || !"ACTIVE".equals(status));
        if (id == actorId && (!"ACTIVE".equals(status) || !nextRoleCodes.contains("ADMIN"))) {
            throw AuthBusinessException.adminProtection();
        }
        if (removesAdmin && mapper.countOtherActiveAdmins(id) == 0) {
            throw AuthBusinessException.adminProtection();
        }

        mapper.updateUser(id, request.displayName().trim(), status, actorId);
        replaceRoles(id, roles, actorId);

        boolean passwordChanged = request.password() != null && !request.password().isBlank();
        if (passwordChanged) {
            mapper.updatePassword(id, passwordEncoder.encode(request.password()), actorId);
        }
        if (!previousRoleCodes.equals(nextRoleCodes)
                || !existing.status().equals(status)
                || passwordChanged) {
            StpUtil.logout(id);
        }

        return toResponse(mapper.findById(id)
                .orElseThrow(AuthBusinessException::userNotFound));
    }

    public List<RoleResponse> listRoles() {
        return mapper.findActiveRoles()
                .stream()
                .map(role -> new RoleResponse(
                        Long.toString(role.id()),
                        role.code(),
                        role.name()
                ))
                .toList();
    }

    private List<AuthRole> validateRoles(List<String> requestedCodes) {
        List<String> normalizedCodes = requestedCodes.stream()
                .map(code -> code.trim().toUpperCase(Locale.ROOT))
                .distinct()
                .sorted()
                .toList();
        List<AuthRole> roles = mapper.findActiveRolesByCodes(normalizedCodes);
        Set<String> foundCodes = roleCodes(roles);
        List<String> missingCodes = normalizedCodes.stream()
                .filter(code -> !foundCodes.contains(code))
                .toList();
        if (!missingCodes.isEmpty()) {
            throw AuthBusinessException.invalidRole(String.join(", ", missingCodes));
        }
        return roles;
    }

    private void replaceRoles(long userId, List<AuthRole> roles, long actorId) {
        mapper.deleteUserRoles(userId);
        roles.forEach(role -> mapper.insertUserRole(userId, role.id(), actorId));
    }

    private Set<String> roleCodes(List<AuthRole> roles) {
        Set<String> codes = new TreeSet<>();
        roles.forEach(role -> codes.add(role.code()));
        return codes;
    }

    private UserResponse toResponse(ManagedUser user) {
        return new UserResponse(
                Long.toString(user.id()),
                user.username(),
                user.displayName(),
                user.status(),
                mapper.findRoleCodes(user.id())
        );
    }

    private String normalizeOptionalStatus(String status) {
        if (status == null || status.isBlank()) {
            return "";
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        validateStatus(normalized);
        return normalized;
    }

    private void validateStatus(String status) {
        if (!"ACTIVE".equals(status) && !"INACTIVE".equals(status)) {
            throw AuthBusinessException.invalidStatus();
        }
    }
}
