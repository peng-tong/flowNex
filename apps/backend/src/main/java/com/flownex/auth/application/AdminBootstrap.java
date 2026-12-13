package com.flownex.auth.application;

import com.flownex.auth.infrastructure.AdminBootstrapMapper;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
public class AdminBootstrap implements ApplicationRunner {

    private final BootstrapAdminProperties properties;
    private final AdminBootstrapMapper mapper;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(
            BootstrapAdminProperties properties,
            AdminBootstrapMapper mapper,
            PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            return;
        }

        String username = properties.getUsername().trim().toLowerCase(Locale.ROOT);
        mapper.insertIfAbsent(
                username,
                passwordEncoder.encode(properties.getPassword()),
                properties.getDisplayName().trim()
        );
        mapper.assignAdminRole(username);
    }
}
