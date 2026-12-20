package com.flownex;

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
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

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
class RolePermissionFlowTest {

    private static final String ADMIN_PASSWORD = "test-admin-password";
    private static final String PURCHASER_NAME = "buyer01";
    private static final String PURCHASER_PASSWORD = "purchase-pass-1";
    private static final List<String> PURCHASER_SEED = List.of(
            "purchase:create",
            "purchase:submit",
            "purchase:view",
            "supplier:manage"
    );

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
        registry.add("flownex.bootstrap-admin.password", () -> ADMIN_PASSWORD);
        registry.add(
                "flownex.order-import.directory",
                () -> Path.of("target", "test-imports").toAbsolutePath().toString()
        );
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void resetRolePermissions() {
        jdbcTemplate.execute("""
                delete from sys_user_role
                 where user_id in (select id from sys_user where username <> 'admin')
                """);
        jdbcTemplate.execute("delete from sys_user where username <> 'admin'");
        jdbcTemplate.execute("truncate table sys_operation_log restart identity");
        jdbcTemplate.execute("delete from sys_role_permission");
        jdbcTemplate.execute("""
                insert into sys_role_permission (role_id, permission_id)
                select role.id, permission.id
                  from sys_role role
                  cross join sys_permission permission
                 where role.code = 'ADMIN'
                """);
        jdbcTemplate.update("""
                insert into sys_role_permission (role_id, permission_id)
                select role.id, permission.id
                  from sys_role role
                  join sys_permission permission
                    on permission.code in ('supplier:manage', 'purchase:view',
                                           'purchase:create', 'purchase:submit')
                 where role.code = 'PURCHASER'
                """);
        jdbcTemplate.update("""
                insert into sys_role_permission (role_id, permission_id)
                select role.id, permission.id
                  from sys_role role
                  join sys_permission permission
                    on permission.code in ('purchase:view', 'purchase:receive',
                                           'inventory:view', 'order:view',
                                           'fulfillment:pick', 'fulfillment:ship')
                 where role.code = 'WAREHOUSE_OPERATOR'
                """);
    }

    @Test
    void returnsEveryPermissionWithGrantedFlag() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);

        MvcResult result = mockMvc.perform(get("/api/v1/roles/PURCHASER/permissions")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleCode").value("PURCHASER"))
                .andReturn();

        JsonNode permissions = read(result).path("data").path("permissions");
        assertThat(permissions.size()).isEqualTo(17);

        Map<String, Boolean> granted = new java.util.LinkedHashMap<>();
        permissions.forEach(node -> granted.put(
                node.path("code").asText(),
                node.path("granted").asBoolean()
        ));
        assertThat(granted).containsEntry("purchase:view", true);
        assertThat(granted).containsEntry("supplier:manage", true);
        assertThat(granted).containsEntry("inventory:view", false);
        assertThat(granted).containsEntry("order:allocate", false);
    }

    @Test
    void updateAppliesToSignedInUserWithoutNewLogin() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);
        createPurchaser(adminToken);
        String purchaserToken = login(PURCHASER_NAME, PURCHASER_PASSWORD);

        mockMvc.perform(get("/api/v1/inventory/stocks")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/purchase-orders")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk());

        List<String> grantedAfter = List.of(
                "purchase:create",
                "purchase:submit",
                "purchase:view",
                "supplier:manage",
                "inventory:view"
        );
        updatePermissions(adminToken, "PURCHASER", grantedAfter);

        mockMvc.perform(get("/api/v1/inventory/stocks")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk());

        updatePermissions(adminToken, "PURCHASER", List.of("purchase:create", "supplier:manage"));

        mockMvc.perform(get("/api/v1/purchase-orders")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isForbidden());

        Long adminLogs = jdbcTemplate.queryForObject(
                """
                select count(*) from sys_operation_log
                 where resource = 'ROLE' and action = 'UPDATE_PERMISSIONS' and result = 'SUCCEEDED'
                """,
                Long.class
        );
        assertThat(adminLogs).isEqualTo(2L);
        String resourceNo = jdbcTemplate.queryForObject(
                """
                select resource_no from sys_operation_log
                 where resource = 'ROLE' and action = 'UPDATE_PERMISSIONS'
                 order by id desc limit 1
                """,
                String.class
        );
        assertThat(resourceNo).isEqualTo("PURCHASER");
    }

    @Test
    void rejectsRemovingSystemManageFromAdministratorRole() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);

        mockMvc.perform(put("/api/v1/roles/ADMIN/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("permissionCodes", List.of(
                                "purchase:view",
                                "inventory:view"
                        )))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROLE_PERMISSION_PROTECTED"));

        Long adminPermissionCount = jdbcTemplate.queryForObject(
                """
                select count(*)
                  from sys_role_permission role_permission
                  join sys_role role on role.id = role_permission.role_id
                 where role.code = 'ADMIN'
                """,
                Long.class
        );
        assertThat(adminPermissionCount).isEqualTo(17L);
    }

    @Test
    void rejectsUnknownPermissionCode() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);

        mockMvc.perform(put("/api/v1/roles/PURCHASER/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("permissionCodes", List.of(
                                "purchase:view",
                                "order:hack"
                        )))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ROLE_PERMISSION_UNKNOWN"));
    }

    @Test
    void rejectsNonAdministratorAccess() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);
        createPurchaser(adminToken);
        String purchaserToken = login(PURCHASER_NAME, PURCHASER_PASSWORD);

        mockMvc.perform(get("/api/v1/roles/PURCHASER/permissions")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/roles/PURCHASER/permissions")
                        .header("Authorization", "Bearer " + purchaserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("permissionCodes", PURCHASER_SEED))))
                .andExpect(status().isForbidden());
    }

    private void updatePermissions(
            String adminToken,
            String roleCode,
            List<String> codes
    ) throws Exception {
        mockMvc.perform(put("/api/v1/roles/" + roleCode + "/permissions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("permissionCodes", codes))))
                .andExpect(status().isOk());
    }

    private void createPurchaser(String adminToken) throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "username", PURCHASER_NAME,
                                "displayName", "采购员一号",
                                "password", PURCHASER_PASSWORD,
                                "roleCodes", List.of("PURCHASER")
                        ))))
                .andExpect(status().isOk());
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return read(result).path("data").path("tokenValue").asText();
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
