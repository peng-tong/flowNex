package com.flownex.auth.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.auth.api.RbacDtos.CreateRoleRequest;
import com.flownex.auth.api.RbacDtos.RenameRoleRequest;
import com.flownex.auth.api.RbacDtos.UpdateRoleResourcesRequest;
import com.flownex.auth.application.RbacService;
import com.flownex.auth.domain.RbacViews.ResourceView;
import com.flownex.auth.domain.RbacViews.RoleResourceView;
import com.flownex.auth.domain.RbacViews.RoleView;
import com.flownex.shared.api.ApiResponse;
import com.flownex.shared.audit.Audited;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class RbacController {

    private final RbacService service;

    public RbacController(RbacService service) {
        this.service = service;
    }

    @GetMapping("/resources")
    public ApiResponse<List<ResourceView>> resources() {
        requireSystemManage();
        return new ApiResponse<>(service.resources());
    }

    @GetMapping("/roles")
    public ApiResponse<List<RoleView>> roles() {
        requireSystemManage();
        return new ApiResponse<>(service.roles());
    }

    @PostMapping("/roles")
    @Audited(resource = "ROLE", action = "CREATE", resourceNo = "#request.code()")
    public ApiResponse<RoleView> createRole(@Valid @RequestBody CreateRoleRequest request) {
        requireSystemManage();
        return new ApiResponse<>(service.createRole(
                request.code(),
                request.name(),
                StpUtil.getLoginIdAsLong()
        ));
    }

    @PutMapping("/roles/{code}")
    @Audited(resource = "ROLE", action = "RENAME", resourceNo = "#code")
    public ApiResponse<RoleView> renameRole(
            @PathVariable String code,
            @Valid @RequestBody RenameRoleRequest request
    ) {
        requireSystemManage();
        return new ApiResponse<>(service.renameRole(
                code,
                request.name(),
                StpUtil.getLoginIdAsLong()
        ));
    }

    @DeleteMapping("/roles/{code}")
    @Audited(resource = "ROLE", action = "DELETE", resourceNo = "#code")
    public ApiResponse<String> deleteRole(@PathVariable String code) {
        requireSystemManage();
        service.deleteRole(code);
        return new ApiResponse<>("OK");
    }

    @GetMapping("/roles/{code}/resources")
    public ApiResponse<RoleResourceView> roleResources(@PathVariable String code) {
        requireSystemManage();
        return new ApiResponse<>(service.roleResources(code));
    }

    @PutMapping("/roles/{code}/resources")
    @Audited(resource = "ROLE", action = "UPDATE_PERMISSIONS", resourceNo = "#code")
    public ApiResponse<RoleResourceView> updateRoleResources(
            @PathVariable String code,
            @Valid @RequestBody UpdateRoleResourcesRequest request
    ) {
        requireSystemManage();
        return new ApiResponse<>(service.updateRoleResources(
                code,
                request.resourceCodes(),
                StpUtil.getLoginIdAsLong()
        ));
    }

    private void requireSystemManage() {
        StpUtil.checkPermission("system:manage");
    }
}
