package com.flownex.auth.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.auth.application.RolePermissionService;
import com.flownex.auth.api.RolePermissionDtos.UpdateRolePermissionsRequest;
import com.flownex.auth.domain.RolePermissionViews.RolePermissionView;
import com.flownex.shared.api.ApiResponse;
import com.flownex.shared.audit.Audited;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/roles")
public class RolePermissionController {

    private final RolePermissionService service;

    public RolePermissionController(RolePermissionService service) {
        this.service = service;
    }

    @GetMapping("/{code}/permissions")
    public ApiResponse<RolePermissionView> permissions(@PathVariable String code) {
        StpUtil.checkPermission("system:manage");
        return new ApiResponse<>(service.detail(code));
    }

    @PutMapping("/{code}/permissions")
    @Audited(resource = "ROLE", action = "UPDATE_PERMISSIONS", resourceNo = "#code")
    public ApiResponse<RolePermissionView> updatePermissions(
            @PathVariable String code,
            @Valid @RequestBody UpdateRolePermissionsRequest request
    ) {
        StpUtil.checkPermission("system:manage");
        return new ApiResponse<>(service.update(
                code,
                request.permissionCodes(),
                StpUtil.getLoginIdAsLong()
        ));
    }
}
