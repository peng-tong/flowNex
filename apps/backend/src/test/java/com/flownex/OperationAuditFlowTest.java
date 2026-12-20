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
class OperationAuditFlowTest {

    private static final String ADMIN_PASSWORD = "test-admin-password";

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
    void resetState() {
        jdbcTemplate.execute("""
                truncate table
                    ff_shipment,
                    ff_pick_task,
                    ff_allocation,
                    inv_ledger,
                    inv_adjustment_line,
                    inv_adjustment,
                    pur_receipt_line,
                    pur_receipt,
                    pur_order_line,
                    pur_order,
                    oms_import_error,
                    oms_import_batch,
                    oms_order_line,
                    oms_order,
                    inv_stock,
                    md_supplier,
                    md_sku,
                    md_product,
                    md_location,
                    md_warehouse,
                    sys_outbox_event,
                    sys_consumed_message,
                    sys_operation_log
                restart identity cascade
                """);
    }

    @Test
    void writesSucceededAndFailedLoginLogsWithoutLeakingPasswords() throws Exception {
        login("admin", ADMIN_PASSWORD);
        OperationLogRow succeeded = latestLog("LOGIN", "SUCCEEDED");
        assertThat(succeeded.username()).isEqualTo("admin");
        assertThat(succeeded.userId()).isEqualTo("1");
        assertThat(succeeded.traceId()).isNotBlank();
        assertThat(succeeded.detail()).doesNotContain(ADMIN_PASSWORD);
        JsonNode successDetail = objectMapper.readTree(succeeded.detail());
        assertThat(successDetail.path("params").path("request").path("password").asText())
                .isEqualTo("***");
        assertThat(successDetail.path("params").path("request").path("username").asText())
                .isEqualTo("admin");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "username", "admin",
                                "password", "wrong-secret-123"
                        ))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_INVALID_CREDENTIALS"));

        OperationLogRow failed = latestLog("LOGIN", "FAILED");
        assertThat(failed.username()).isEqualTo("admin");
        assertThat(failed.userId()).isNull();
        assertThat(failed.detail()).doesNotContain("wrong-secret-123");
        JsonNode failureDetail = objectMapper.readTree(failed.detail());
        assertThat(failureDetail.path("errorCode").asText())
                .isEqualTo("AUTH_INVALID_CREDENTIALS");
        assertThat(failureDetail.path("params").path("request").path("password").asText())
                .isEqualTo("***");
    }

    @Test
    void recordsFailedBusinessActionWithErrorCode() throws Exception {
        String token = login("admin", ADMIN_PASSWORD);

        mockMvc.perform(post("/api/v1/purchase-orders/999999/approve")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PURCHASE_ORDER_NOT_FOUND"));

        OperationLogRow failed = latestLog("APPROVE", "FAILED");
        assertThat(failed.resource()).isEqualTo("PURCHASE_ORDER");
        JsonNode detail = objectMapper.readTree(failed.detail());
        assertThat(detail.path("errorCode").asText()).isEqualTo("PURCHASE_ORDER_NOT_FOUND");
    }

    @Test
    void exposesOperationLogQueryOnlyToAuditPermission() throws Exception {
        String adminToken = login("admin", ADMIN_PASSWORD);

        mockMvc.perform(get("/api/v1/operation-logs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.total").isNumber());

        mockMvc.perform(get("/api/v1/operation-logs")
                        .param("result", "SUCCEEDED")
                        .param("resource", "AUTH")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].result").value("SUCCEEDED"));

        createUser(adminToken, "buyer01", "PURCHASER", "purchase-pass-1");
        String purchaserToken = login("buyer01", "purchase-pass-1");

        mockMvc.perform(get("/api/v1/operation-logs")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsSecondActiveWarehouseForTheOrganization() throws Exception {
        String token = login("admin", ADMIN_PASSWORD);

        mockMvc.perform(post("/api/v1/warehouses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "code", "WH-SH-01",
                                "name", "上海主仓",
                                "status", "ACTIVE"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        mockMvc.perform(post("/api/v1/warehouses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "code", "WH-SH-02",
                                "name", "上海备用仓",
                                "status", "ACTIVE"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WAREHOUSE_ACTIVE_LIMIT"));

        MvcResult inactive = mockMvc.perform(post("/api/v1/warehouses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "code", "WH-SH-03",
                                "name", "上海备用仓 B",
                                "status", "INACTIVE"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"))
                .andReturn();
        String inactiveId = read(inactive).path("data").path("id").asText();

        mockMvc.perform(put("/api/v1/warehouses/" + inactiveId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "code", "WH-SH-03",
                                "name", "上海备用仓 B",
                                "status", "ACTIVE"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WAREHOUSE_ACTIVE_LIMIT"));

        Long activeCount = jdbcTemplate.queryForObject(
                "select count(*) from md_warehouse where status = 'ACTIVE'",
                Long.class
        );
        assertThat(activeCount).isEqualTo(1L);
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return read(result).path("data").path("tokenValue").asText();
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

    private OperationLogRow latestLog(String action, String result) {
        return jdbcTemplate.queryForObject(
                """
                select resource,
                       coalesce(username, '') as username,
                       coalesce(user_id::text, '') as user_id,
                       coalesce(trace_id, '') as trace_id,
                       coalesce(resource_no, '') as resource_no,
                       coalesce(detail::text, '') as detail
                  from sys_operation_log
                 where action = ?
                   and result = ?
                 order by id desc
                 limit 1
                """,
                (rs, rowNum) -> new OperationLogRow(
                        rs.getString("resource"),
                        rs.getString("username"),
                        rs.getString("user_id").isEmpty() ? null : rs.getString("user_id"),
                        rs.getString("trace_id"),
                        rs.getString("resource_no"),
                        rs.getString("detail")
                ),
                action,
                result
        );
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private record OperationLogRow(
            String resource,
            String username,
            String userId,
            String traceId,
            String resourceNo,
            String detail
    ) {
    }
}
