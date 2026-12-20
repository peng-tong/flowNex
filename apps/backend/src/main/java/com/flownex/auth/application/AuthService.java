package com.flownex.auth.application;

import cn.dev33.satoken.stp.SaTokenInfo;
import cn.dev33.satoken.stp.StpUtil;
import com.flownex.auth.api.CurrentUserResponse;
import com.flownex.auth.api.LoginResponse;
import com.flownex.auth.domain.AuthUser;
import com.flownex.auth.infrastructure.AuthUserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthService {

    private final AuthUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public AuthService(AuthUserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public AuthUser authenticate(String username, String password) {
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        AuthUser user = userMapper.findByUsername(normalizedUsername)
                .orElseThrow(InvalidCredentialsException::new);

        if (!user.isActive() || !passwordEncoder.matches(password, user.passwordHash())) {
            throw new InvalidCredentialsException();
        }

        return user;
    }

    public LoginResponse login(String username, String password) {
        AuthUser user = authenticate(username, password);
        StpUtil.login(user.id());
        StpUtil.getSession().set("username", user.username());
        SaTokenInfo tokenInfo = StpUtil.getTokenInfo();
        return new LoginResponse(
                tokenInfo.getTokenName(),
                tokenInfo.getTokenValue(),
                tokenInfo.getTokenTimeout()
        );
    }

    public CurrentUserResponse currentUser(long userId) {
        AuthUser user = userMapper.findById(userId)
                .filter(AuthUser::isActive)
                .orElseThrow(InvalidCredentialsException::new);

        return new CurrentUserResponse(
                Long.toString(user.id()),
                user.username(),
                user.displayName(),
                userMapper.findRoleCodes(user.id()),
                userMapper.findPermissionCodes(user.id())
        );
    }

    public void logout() {
        StpUtil.logout();
    }
}
