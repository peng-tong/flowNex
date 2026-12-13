package com.flownex.shared.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import com.flownex.auth.application.AuthBusinessException;
import com.flownex.auth.infrastructure.AuthUserMapper;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SaTokenConfiguration implements WebMvcConfigurer {

    private final AuthUserMapper userMapper;

    public SaTokenConfiguration(AuthUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handler -> SaRouter
                        .match("/api/v1/**")
                        .notMatch(
                                "/api/v1/auth/login",
                                "/api/v1/system/ping",
                                "/api/v1/system/status"
                        )
                        .check(route -> {
                            StpUtil.checkLogin();
                            long userId = StpUtil.getLoginIdAsLong();
                            if (!userMapper.isActive(userId)) {
                                StpUtil.logout(userId);
                                throw AuthBusinessException.accountDisabled();
                            }
                        })))
                .addPathPatterns("/**");
    }
}
