package com.flownex.auth.application;

import cn.dev33.satoken.stp.StpInterface;
import com.flownex.auth.infrastructure.AuthUserMapper;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AuthPermissionProvider implements StpInterface {

    private final AuthUserMapper userMapper;

    public AuthPermissionProvider(AuthUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return userMapper.findPermissionCodes(toUserId(loginId));
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return userMapper.findRoleCodes(toUserId(loginId));
    }

    private long toUserId(Object loginId) {
        return Long.parseLong(String.valueOf(loginId));
    }
}
