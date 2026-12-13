package com.flownex.shared.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.connection.Connection;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class SystemStatusService {

    private static final Logger log = LoggerFactory.getLogger(SystemStatusService.class);

    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate redisTemplate;
    private final ConnectionFactory rabbitConnectionFactory;

    public SystemStatusService(
            JdbcTemplate jdbcTemplate,
            StringRedisTemplate redisTemplate,
            ConnectionFactory rabbitConnectionFactory
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.rabbitConnectionFactory = rabbitConnectionFactory;
    }

    public Map<String, Object> currentStatus() {
        Map<String, String> components = new LinkedHashMap<>();
        components.put("api", "UP");
        components.put("postgres", check("postgres", () -> {
            Integer value = jdbcTemplate.queryForObject("select 1", Integer.class);
            return value != null && value == 1;
        }));
        components.put("redis", check("redis", () -> {
            try (RedisConnection connection = redisTemplate.getConnectionFactory().getConnection()) {
                return "PONG".equalsIgnoreCase(connection.ping());
            }
        }));
        components.put("rabbitmq", check("rabbitmq", () -> {
            try (Connection connection = rabbitConnectionFactory.createConnection()) {
                return connection.isOpen();
            }
        }));

        boolean allUp = components.values().stream().allMatch("UP"::equals);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", allUp ? "UP" : "DEGRADED");
        result.put("components", components);
        result.put("checkedAt", Instant.now().toString());
        return result;
    }

    private String check(String component, CheckedOperation operation) {
        try {
            return operation.execute() ? "UP" : "DOWN";
        } catch (Exception exception) {
            log.warn("System status check failed for {}", component, exception);
            return "DOWN";
        }
    }

    @FunctionalInterface
    private interface CheckedOperation {
        boolean execute() throws Exception;
    }
}
