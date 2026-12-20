package com.flownex.auth.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.auth.application.AuthService;
import com.flownex.shared.api.ApiResponse;
import com.flownex.shared.audit.Audited;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Audited(resource = "AUTH", action = "LOGIN", actor = "#request.username()")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return new ApiResponse<>(authService.login(request.username(), request.password()));
    }

    @GetMapping("/me")
    public ApiResponse<CurrentUserResponse> currentUser() {
        return new ApiResponse<>(authService.currentUser(StpUtil.getLoginIdAsLong()));
    }

    @PostMapping("/logout")
    public ApiResponse<String> logout() {
        authService.logout();
        return new ApiResponse<>("OK");
    }
}
