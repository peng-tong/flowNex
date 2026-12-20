package com.flownex.auth.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.auth.application.UserManagementService;
import com.flownex.shared.api.ApiResponse;
import com.flownex.shared.audit.Audited;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1")
public class UserManagementController {

    private final UserManagementService userManagementService;

    public UserManagementController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @GetMapping("/users")
    public ApiResponse<UserPageResponse> listUsers(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        requireSystemManage();
        return new ApiResponse<>(userManagementService.listUsers(
                keyword,
                status,
                page,
                pageSize
        ));
    }

    @PostMapping("/users")
    @Audited(resource = "USER", action = "CREATE", resourceNo = "#request.username()")
    public ApiResponse<UserResponse> createUser(
            @Valid @RequestBody CreateUserRequest request
    ) {
        requireSystemManage();
        return new ApiResponse<>(userManagementService.createUser(
                request,
                StpUtil.getLoginIdAsLong()
        ));
    }

    @PutMapping("/users/{id}")
    @Audited(resource = "USER", action = "UPDATE", resourceNo = "#id")
    public ApiResponse<UserResponse> updateUser(
            @PathVariable long id,
            @Valid @RequestBody UpdateUserRequest request
    ) {
        requireSystemManage();
        return new ApiResponse<>(userManagementService.updateUser(
                id,
                request,
                StpUtil.getLoginIdAsLong()
        ));
    }

    @GetMapping("/roles")
    public ApiResponse<List<RoleResponse>> listRoles() {
        requireSystemManage();
        return new ApiResponse<>(userManagementService.listRoles());
    }

    private void requireSystemManage() {
        StpUtil.checkPermission("system:manage");
    }
}
