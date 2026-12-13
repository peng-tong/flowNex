package com.flownex.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class UserManagementFlowTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:17-alpine");

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7.4-alpine"))
                    .withExposedPorts(6379)
                    .waitingFor(Wait.forListeningPort());

    @Container
    static final GenericContainer<?> RABBITMQ =
            new GenericContainer<>(DockerImageName.parse("rabbitmq:4-management-alpine"))
                    .withEnv("RABBITMQ_DEFAULT_USER", "flownex")
                    .withEnv("RABBITMQ_DEFAULT_PASS", "flownex_dev")
                    .withExposedPorts(5672)
                    .waitingFor(Wait.forListeningPort());

    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.rabbitmq.host", RABBITMQ::getHost);
        registry.add("spring.rabbitmq.port", () -> RABBITMQ.getMappedPort(5672));
        registry.add("spring.rabbitmq.username", () -> "flownex");
        registry.add("spring.rabbitmq.password", () -> "flownex_dev");
        registry.add("flownex.bootstrap-admin.username", () -> "admin");
        registry.add("flownex.bootstrap-admin.password", () -> "test-admin-password");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void resetUsersAndAdmin() {
        jdbcTemplate.update("""
                delete from sys_user_role
                 where user_id in (select id from sys_user where username <> 'admin')
                """);
        jdbcTemplate.update("delete from sys_user where username <> 'admin'");
        jdbcTemplate.update("update sys_user set status = 'ACTIVE' where username = 'admin'");
        jdbcTemplate.update("""
                insert into sys_user_role (user_id, role_id)
                select user_account.id, role.id
                  from sys_user user_account
                  join sys_role role on role.code = 'ADMIN'
                 where user_account.username = 'admin'
                on conflict do nothing
                """);
    }

    @Test
    void adminCreatesAUserAndCanFilterTheUserList() throws Exception {
        String adminToken = loginAndGetToken("admin", "test-admin-password");

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "Purchaser.One",
                                  "displayName": "Primary Buyer",
                                  "password": "purchaser-password",
                                  "roleCodes": ["PURCHASER"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("purchaser.one"))
                .andExpect(jsonPath("$.data.displayName").value("Primary Buyer"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.roles[0]").value("PURCHASER"));

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("keyword", "buyer")
                        .param("page", "1")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].username").value("purchaser.one"))
                .andExpect(jsonPath("$.data.items[0].roles[0]").value("PURCHASER"));

        String passwordHash = jdbcTemplate.queryForObject("""
                select password_hash from sys_user where username = 'purchaser.one'
                """, String.class);
        assertThat(passwordHash)
                .isNotEqualTo("purchaser-password")
                .startsWith("$2");
    }

    @Test
    void purchaserCannotUseSystemManagementApis() throws Exception {
        String adminToken = loginAndGetToken("admin", "test-admin-password");
        createUser(adminToken, "buyer01", "PURCHASER");
        String purchaserToken = loginAndGetToken("buyer01", "user-password");

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_PERMISSION_DENIED"));
    }

    @Test
    void duplicateUsernameIsRejectedWithAStableError() throws Exception {
        String adminToken = loginAndGetToken("admin", "test-admin-password");
        createUser(adminToken, "duplicate-user", "PURCHASER");

        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "duplicate-user",
                                  "displayName": "Duplicate User",
                                  "password": "user-password",
                                  "roleCodes": ["PURCHASER"]
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_USERNAME_EXISTS"));
    }

    @Test
    void disablingUserInvalidatesAnExistingSession() throws Exception {
        String adminToken = loginAndGetToken("admin", "test-admin-password");
        long userId = createUser(adminToken, "disabled-user", "WAREHOUSE_OPERATOR");
        String userToken = loginAndGetToken("disabled-user", "user-password");

        mockMvc.perform(put("/api/v1/users/{id}", userId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName": "Disabled User",
                                  "status": "INACTIVE",
                                  "roleCodes": ["WAREHOUSE_OPERATOR"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_NOT_LOGGED_IN"));
    }

    @Test
    void administratorCannotDisableOwnAccount() throws Exception {
        String adminToken = loginAndGetToken("admin", "test-admin-password");
        Long adminId = jdbcTemplate.queryForObject(
                "select id from sys_user where username = 'admin'",
                Long.class
        );

        mockMvc.perform(put("/api/v1/users/{id}", adminId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName": "Administrator",
                                  "status": "INACTIVE",
                                  "roleCodes": ["ADMIN"]
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_ADMIN_PROTECTION"));
    }

    @Test
    void rolesEndpointReturnsAssignableBaseRoles() throws Exception {
        String adminToken = loginAndGetToken("admin", "test-admin-password");

        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].code").value("ADMIN"))
                .andExpect(jsonPath("$.data[1].code").value("PURCHASER"))
                .andExpect(jsonPath("$.data[2].code").value("WAREHOUSE_OPERATOR"));
    }

    private long createUser(String adminToken, String username, String roleCode) throws Exception {
        String response = mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateUserFixture(
                                username,
                                username,
                                "user-password",
                                java.util.List.of(roleCode)
                        ))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return Long.parseLong(objectMapper.readTree(response)
                .path("data")
                .path("id")
                .asText());
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        String response = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginFixture(username, password))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode body = objectMapper.readTree(response);
        return body.path("data").path("tokenValue").asText();
    }

    private record LoginFixture(String username, String password) {
    }

    private record CreateUserFixture(
            String username,
            String displayName,
            String password,
            java.util.List<String> roleCodes
    ) {
    }
}
