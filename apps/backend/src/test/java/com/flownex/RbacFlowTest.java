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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RbacFlowTest {

    private static final String ADMIN_PASSWORD = "test-admin-password";
    private static final String PURCHASER_NAME = "buyer01";
    private static final String PURCHASER_PASSWORD = "purchase-pass-1";
    private static final List<String> PURCHASER_GRANTS = List.of(
            "menu:masterdata",
            "menu:procurement",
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
    void resetRbacState() {
        jdbcTemplate.execute("""
                delete from sys_user_role
                 where user_id in (select id from sys_user where username <> 'admin')
                """);
        jdbcTemplate.execute("delete from sys_user where username <> 'admin'");
        jdbcTemplate.execute("truncate table sys_operation_log restart identity");
        jdbcTemplate.execute(
                "delete from sys_role_resource where role_id in "
                        + "(select id from sys_role where code not in "
                        + "('ADMIN', 'PURCHASER', 'WAREHOUSE_OPERATOR'))"
        );
        jdbcTemplate.execute(
                "delete from sys_role where code not in ('ADMIN', 'PURCHASER', 'WAREHOUSE_OPERATOR')"
        );
        jdbcTemplate.execute("delete from sys_role_resource");
        jdbcTemplate.update("""
                insert into sys_role_resource (role_id, resource_id)
                select role.id, resource.id
                  from sys_role role
                  cross join sys_resource resource
                 where role.code = 'ADMIN'
                """);
        jdbcTemplate.update("""
                insert into sys_role_resource (role_id, resource_id)
                select role.id, resource.id
                  from sys_role role
                  join sys_resource resource
                    on resource.code in ('menu:masterdata', 'menu:procurement',
                                         'purchase:create', 'purchase:submit',
                                         'purchase:view', 'supplier:manage')
                 where role.code = 'PURCHASER'
                """);
        jdbcTemplate.update("""
                insert into sys_role_resource (role_id, resource_id)
                select role.id, resource.id
                  from sys_role role
                  join sys_resource resource
                    on resource.code in ('menu:procurement', 'menu:inventory',
                                         'menu:orders', 'menu:fulfillment',
                                         'purchase:view', 'purchase:receive',
                                         'inventory:view', 'order:view',
                                         'fulfillment:pick', 'fulfillment:ship')
                 where role.code = 'WAREHOUSE_OPERATOR'
                """);
        jdbcTemplate.update("update sys_role set name = 'Administrator' where code = 'ADMIN'");
        jdbcTemplate.update("update sys_role set name = '采购员' where code = 'PURCHASER'");
        jdbcTemplate.update("update sys_role set name = '仓库操作员' where code = 'WAREHOUSE_OPERATOR'");
    }

    @Test
    void exposesBuiltinResourcesAndChineseRoles() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);

        MvcResult resourceResult = mockMvc.perform(get("/api/v1/resources")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(25))
                .andReturn();
        JsonNode resources = read(resourceResult).path("data");
        JsonNode purchaseMenu = findResource(resources, "menu:procurement");
        assertThat(purchaseMenu.path("type").asText()).isEqualTo("MENU");
        assertThat(purchaseMenu.path("routePath").asText()).isEqualTo("/procurement");
        JsonNode approve = findResource(resources, "purchase:approve");
        assertThat(approve.path("type").asText()).isEqualTo("ACTION");
        assertThat(approve.path("parentCode").asText()).isEqualTo("menu:procurement");

        mockMvc.perform(get("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].code").value("ADMIN"))
                .andExpect(jsonPath("$.data[1].code").value("PURCHASER"))
                .andExpect(jsonPath("$.data[1].name").value("采购员"))
                .andExpect(jsonPath("$.data[2].code").value("WAREHOUSE_OPERATOR"))
                .andExpect(jsonPath("$.data[2].name").value("仓库操作员"));
    }

    @Test
    void grantsApplyToSignedInUserImmediately() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);
        createUser(adminToken, PURCHASER_NAME, "PURCHASER", PURCHASER_PASSWORD);
        String purchaserToken = login(PURCHASER_NAME, PURCHASER_PASSWORD);

        mockMvc.perform(get("/api/v1/inventory/stocks")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isForbidden());

        updateGrants(
                adminToken,
                "PURCHASER",
                List.of(
                        "menu:masterdata",
                        "menu:procurement",
                        "menu:inventory",
                        "purchase:create",
                        "purchase:submit",
                        "purchase:view",
                        "supplier:manage",
                        "inventory:view"
                )
        );

        mockMvc.perform(get("/api/v1/inventory/stocks")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.permissions", org.hamcrest.Matchers.hasItem("menu:inventory")));

        updateGrants(adminToken, "PURCHASER", List.of("menu:procurement", "purchase:create"));

        mockMvc.perform(get("/api/v1/purchase-orders")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isForbidden());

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
    void supportsRoleLifecycle() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);

        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "AFTER_SALES", "name", "售后专员"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("AFTER_SALES"))
                .andExpect(jsonPath("$.data.name").value("售后专员"))
                .andExpect(jsonPath("$.data.resourceCount").value(0));

        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "AFTER_SALES", "name", "重复角色"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROLE_CODE_EXISTS"));

        mockMvc.perform(put("/api/v1/roles/AFTER_SALES")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "售后支持"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("售后支持"));

        updateGrants(adminToken, "AFTER_SALES", List.of("menu:orders", "order:view"));
        createUser(adminToken, "after01", "AFTER_SALES", "after-pass-1");
        String afterToken = login("after01", "after-pass-1");
        mockMvc.perform(get("/api/v1/orders")
                        .header("Authorization", "Bearer " + afterToken))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/roles/AFTER_SALES")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROLE_IN_USE"));

        mockMvc.perform(delete("/api/v1/roles/ADMIN")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROLE_BUILTIN_PROTECTED"));

        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "TEMP_ROLE", "name", "临时角色"))))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/roles/TEMP_ROLE")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsProtectionAndInvalidInput() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);

        mockMvc.perform(put("/api/v1/roles/ADMIN/resources")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("resourceCodes", List.of("menu:orders")))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROLE_PERMISSION_PROTECTED"));

        mockMvc.perform(put("/api/v1/roles/PURCHASER/resources")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("resourceCodes", List.of("menu:orders", "order:hack")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RESOURCE_UNKNOWN"));

        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "bad code", "name", "非法"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsNonAdministratorAccess() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);
        createUser(adminToken, PURCHASER_NAME, "PURCHASER", PURCHASER_PASSWORD);
        String purchaserToken = login(PURCHASER_NAME, PURCHASER_PASSWORD);

        mockMvc.perform(get("/api/v1/resources")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/roles/PURCHASER/resources")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/roles")
                        .header("Authorization", "Bearer " + purchaserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "HACK", "name", "越权角色"))))
                .andExpect(status().isForbidden());
    }

    private void updateGrants(
            String adminToken,
            String roleCode,
            List<String> codes
    ) throws Exception {
        mockMvc.perform(put("/api/v1/roles/" + roleCode + "/resources")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("resourceCodes", codes))))
                .andExpect(status().isOk());
    }

    private void createUser(
            String adminToken,
            String username,
            String roleCode,
            String password
    ) throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "username", username,
                                "displayName", username,
                                "password", password,
                                "roleCodes", List.of(roleCode)
                        ))))
                .andExpect(status().isOk());
    }

    private JsonNode findResource(JsonNode resources, String code) {
        for (JsonNode node : resources) {
            if (code.equals(node.path("code").asText())) {
                return node;
            }
        }
        throw new AssertionError("resource not found: " + code);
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
