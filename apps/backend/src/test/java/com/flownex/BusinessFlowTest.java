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
import org.springframework.mock.web.MockMultipartFile;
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

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BusinessFlowTest {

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
    void resetBusinessData() {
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
                    sys_consumed_message
                restart identity cascade
                """);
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
    void completesPurchaseAllocationPickingAndIdempotentShipment() throws Exception {
        String token = login("admin", "test-admin-password");
        BusinessFixture fixture = createBusinessFixture(token, 0);

        JsonNode purchase = postJson(token, "/api/v1/purchase-orders", Map.of(
                "supplierId", Long.toString(fixture.supplierId()),
                "warehouseId", Long.toString(fixture.warehouseId()),
                "lines", java.util.List.of(Map.of(
                        "skuId", Long.toString(fixture.skuId()),
                        "orderedQty", 10,
                        "unitPrice", 5
                ))
        ));
        long purchaseId = purchase.path("id").asLong();
        assertThat(purchase.path("status").asText()).isEqualTo("DRAFT");

        postJson(token, "/api/v1/purchase-orders/" + purchaseId + "/submit", Map.of());
        postJson(token, "/api/v1/purchase-orders/" + purchaseId + "/approve", Map.of());
        JsonNode receipt = postJson(
                token,
                "/api/v1/purchase-orders/" + purchaseId + "/receipts",
                Map.of("lines", java.util.List.of(Map.of(
                        "purchaseOrderLineId", purchase.path("lines").get(0).path("id").asText(),
                        "receivedQty", 10,
                        "targetLocationId", Long.toString(fixture.locationId())
                )))
        );
        assertThat(receipt.path("orderStatus").asText()).isEqualTo("COMPLETED");
        assertStock(fixture.skuId(), fixture.warehouseId(), fixture.locationId(), 10, 0);
        assertThat(ledgerCount("PURCHASE_RECEIPT")).isEqualTo(1);

        JsonNode order = createOrder(token, fixture.skuId(), "TAOBAO", "ORDER-001", 4);
        long orderId = order.path("id").asLong();
        JsonNode allocated = postJson(
                token,
                "/api/v1/orders/" + orderId + "/allocate",
                Map.of()
        );
        assertThat(allocated.path("status").asText()).isEqualTo("ALLOCATED");
        assertStock(fixture.skuId(), fixture.warehouseId(), fixture.locationId(), 10, 4);

        JsonNode tasks = getJson(token, "/api/v1/pick-tasks?status=PENDING&page=1&pageSize=20")
                .path("items");
        assertThat(tasks.size()).isEqualTo(1);
        long taskId = tasks.get(0).path("id").asLong();
        postJson(token, "/api/v1/pick-tasks/" + taskId + "/start", Map.of());
        postJson(
                token,
                "/api/v1/pick-tasks/" + taskId + "/complete",
                Map.of("pickedQty", 4)
        );
        assertThat(getJson(token, "/api/v1/orders/" + orderId).path("status").asText())
                .isEqualTo("PICKED");

        JsonNode shipment = postJson(
                token,
                "/api/v1/orders/" + orderId + "/ship",
                Map.of("carrier", "SF Express", "trackingNo", "SF-001")
        );
        String shipmentNo = shipment.path("shipmentNo").asText();
        assertStock(fixture.skuId(), fixture.warehouseId(), fixture.locationId(), 6, 0);
        assertThat(ledgerCount("ORDER_SHIPMENT")).isEqualTo(1);

        JsonNode repeated = postJson(
                token,
                "/api/v1/orders/" + orderId + "/ship",
                Map.of("carrier", "SF Express", "trackingNo", "SF-001")
        );
        assertThat(repeated.path("shipmentNo").asText()).isEqualTo(shipmentNo);
        assertStock(fixture.skuId(), fixture.warehouseId(), fixture.locationId(), 6, 0);
        assertThat(ledgerCount("ORDER_SHIPMENT")).isEqualTo(1);
    }

    @Test
    void rejectsOversellingAndCancellationAfterPicking() throws Exception {
        String token = login("admin", "test-admin-password");
        BusinessFixture fixture = createBusinessFixture(token, 2);

        JsonNode first = createOrder(token, fixture.skuId(), "TAOBAO", "CANCEL-001", 2);
        postJson(token, "/api/v1/orders/" + first.path("id").asLong() + "/allocate", Map.of());
        postJson(token, "/api/v1/orders/" + first.path("id").asLong() + "/cancel", Map.of());
        assertStock(fixture.skuId(), fixture.warehouseId(), fixture.locationId(), 2, 0);

        JsonNode second = createOrder(token, fixture.skuId(), "TAOBAO", "OVERSELL-001", 3);
        mockMvc.perform(post("/api/v1/orders/{id}/allocate", second.path("id").asLong())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVENTORY_INSUFFICIENT"));
        assertStock(fixture.skuId(), fixture.warehouseId(), fixture.locationId(), 2, 0);
        assertThat(getJson(token, "/api/v1/orders/" + second.path("id").asLong())
                .path("status").asText())
                .isEqualTo("PENDING_ALLOCATION");

        JsonNode third = createOrder(token, fixture.skuId(), "TAOBAO", "PICKED-CANCEL-001", 1);
        postJson(token, "/api/v1/orders/" + third.path("id").asLong() + "/allocate", Map.of());
        JsonNode tasks = getJson(token, "/api/v1/pick-tasks?status=PENDING&page=1&pageSize=20")
                .path("items");
        postJson(token, "/api/v1/pick-tasks/" + tasks.get(0).path("id").asLong() + "/start", Map.of());

        mockMvc.perform(post("/api/v1/orders/{id}/cancel", third.path("id").asLong())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_CANCEL_NOT_ALLOWED"));
        assertStock(fixture.skuId(), fixture.warehouseId(), fixture.locationId(), 2, 1);
    }

    @Test
    void importsCsvAsynchronouslyWithRowLevelErrorsAndDeduplication() throws Exception {
        String token = login("admin", "test-admin-password");
        BusinessFixture fixture = createBusinessFixture(token, 1);
        String csv = """
                channel_code,external_order_no,recipient_name,recipient_phone,shipping_address,sku_code,ordered_qty,unit_price,remark
                SHOPIFY,IMPORT-001,Alice,13800000000,Shanghai Test Road,SKU-001,2,8.50,first
                SHOPIFY,IMPORT-002,Bob,13900000000,Shanghai Test Road,MISSING-SKU,1,1.00,bad
                """;
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "orders.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );

        MvcResult upload = mockMvc.perform(multipart("/api/v1/orders/imports")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long batchId = objectMapper.readTree(upload.getResponse().getContentAsString())
                .path("data")
                .path("id")
                .asLong();

        JsonNode detail = awaitImport(batchId, token);
        assertThat(detail.path("batch").path("status").asText())
                .isEqualTo("PARTIAL_FAILED");
        assertThat(detail.path("batch").path("successRows").asInt()).isEqualTo(1);
        assertThat(detail.path("batch").path("failedRows").asInt()).isEqualTo(1);
        assertThat(detail.path("errors").get(0).path("lineNumber").asInt()).isEqualTo(3);
        assertThat(detail.path("errors").get(0).path("errorCode").asText())
                .isEqualTo("SKU_NOT_FOUND");

        JsonNode importedOrders = getJson(
                token,
                "/api/v1/orders?keyword=IMPORT-001&page=1&pageSize=20"
        );
        assertThat(importedOrders.path("total").asLong()).isEqualTo(1);

        MockMultipartFile duplicate = new MockMultipartFile(
                "file",
                "orders-again.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );
        MvcResult secondUpload = mockMvc.perform(multipart("/api/v1/orders/imports")
                        .file(duplicate)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        long duplicateBatchId = objectMapper.readTree(
                secondUpload.getResponse().getContentAsString()
        ).path("data").path("id").asLong();
        JsonNode duplicateDetail = awaitImport(duplicateBatchId, token);
        assertThat(duplicateDetail.path("batch").path("status").asText())
                .isEqualTo("FAILED");
        assertThat(duplicateDetail.path("errors").toString())
                .contains("ORDER_DUPLICATE");
        assertThat(getJson(token, "/api/v1/orders?keyword=IMPORT-001&page=1&pageSize=20")
                .path("total").asLong())
                .isEqualTo(1);
        assertThat(fixture.skuId()).isPositive();
    }

    @Test
    void enforcesPurchaserRolePermissions() throws Exception {
        String adminToken = login("admin", "test-admin-password");
        createUser(adminToken, "buyer-flow", "PURCHASER");
        String purchaserToken = login("buyer-flow", "user-password");

        mockMvc.perform(get("/api/v1/inventory/stocks")
                        .header("Authorization", "Bearer " + purchaserToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_PERMISSION_DENIED"));

        mockMvc.perform(post("/api/v1/orders/simulate")
                        .header("Authorization", "Bearer " + purchaserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipientName": "Denied",
                                  "recipientPhone": "13800000000",
                                  "shippingAddress": "Test",
                                  "lines": [{"skuId": "1", "orderedQty": 1, "unitPrice": 1}]
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_PERMISSION_DENIED"));
    }

    private BusinessFixture createBusinessFixture(String token, long stockQty) throws Exception {
        JsonNode warehouse = postJson(token, "/api/v1/warehouses", Map.of(
                "code", "WH-001",
                "name", "Main Warehouse"
        ));
        long warehouseId = warehouse.path("id").asLong();
        JsonNode location = postJson(token, "/api/v1/locations", Map.of(
                "warehouseId", Long.toString(warehouseId),
                "code", "A-01",
                "name", "Picking A-01"
        ));
        JsonNode product = postJson(token, "/api/v1/products", Map.of(
                "code", "PRODUCT-001",
                "name", "Test Product"
        ));
        JsonNode sku = postJson(token, "/api/v1/skus", Map.of(
                "productId", product.path("id").asText(),
                "code", "SKU-001",
                "name", "Test SKU",
                "unit", "piece"
        ));
        JsonNode supplier = postJson(token, "/api/v1/suppliers", Map.of(
                "code", "SUPPLIER-001",
                "name", "Test Supplier"
        ));

        if (stockQty > 0) {
            JsonNode purchase = postJson(token, "/api/v1/purchase-orders", Map.of(
                    "supplierId", supplier.path("id").asText(),
                    "warehouseId", Long.toString(warehouseId),
                    "lines", java.util.List.of(Map.of(
                            "skuId", sku.path("id").asText(),
                            "orderedQty", stockQty,
                            "unitPrice", 1
                    ))
            ));
            long purchaseId = purchase.path("id").asLong();
            postJson(token, "/api/v1/purchase-orders/" + purchaseId + "/submit", Map.of());
            postJson(token, "/api/v1/purchase-orders/" + purchaseId + "/approve", Map.of());
            postJson(
                    token,
                    "/api/v1/purchase-orders/" + purchaseId + "/receipts",
                    Map.of("lines", java.util.List.of(Map.of(
                            "purchaseOrderLineId", purchase.path("lines").get(0).path("id").asText(),
                            "receivedQty", stockQty,
                            "targetLocationId", location.path("id").asText()
                    )))
            );
        }

        return new BusinessFixture(
                warehouseId,
                location.path("id").asLong(),
                sku.path("id").asLong(),
                supplier.path("id").asLong()
        );
    }

    private JsonNode createOrder(
            String token,
            long skuId,
            String channelCode,
            String externalOrderNo,
            long quantity
    ) throws Exception {
        return postJson(token, "/api/v1/orders", Map.of(
                "channelCode", channelCode,
                "externalOrderNo", externalOrderNo,
                "recipientName", "FlowNex Customer",
                "recipientPhone", "13800000000",
                "shippingAddress", "Shanghai Test Address",
                "remark", "integration test",
                "lines", java.util.List.of(Map.of(
                        "skuId", Long.toString(skuId),
                        "orderedQty", quantity,
                        "unitPrice", 9.90
                ))
        ));
    }

    private JsonNode awaitImport(long batchId, String token) throws Exception {
        long deadline = System.nanoTime() + 30_000_000_000L;
        JsonNode detail = null;
        while (System.nanoTime() < deadline) {
            detail = getJson(token, "/api/v1/orders/imports/" + batchId);
            String status = detail.path("batch").path("status").asText();
            if (java.util.Set.of("SUCCEEDED", "PARTIAL_FAILED", "FAILED").contains(status)) {
                return detail;
            }
            Thread.sleep(250);
        }
        fail("CSV import did not finish. Last response: " + detail);
        return detail;
    }

    private void assertStock(
            long skuId,
            long warehouseId,
            long locationId,
            long onHand,
            long allocated
    ) {
        Map<String, Object> stock = jdbcTemplate.queryForMap("""
                select on_hand_qty, allocated_qty
                  from inv_stock
                 where sku_id = ?
                   and warehouse_id = ?
                   and location_id = ?
                """, skuId, warehouseId, locationId);
        assertThat(((Number) stock.get("on_hand_qty")).longValue()).isEqualTo(onHand);
        assertThat(((Number) stock.get("allocated_qty")).longValue()).isEqualTo(allocated);
    }

    private int ledgerCount(String ledgerType) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from inv_ledger where ledger_type = ?",
                Integer.class,
                ledgerType
        );
        return count == null ? 0 : count;
    }

    private void createUser(String adminToken, String username, String roleCode) throws Exception {
        postJson(adminToken, "/api/v1/users", Map.of(
                "username", username,
                "displayName", username,
                "password", "user-password",
                "roleCodes", java.util.List.of(roleCode)
        ));
    }

    private JsonNode postJson(String token, String path, Object payload) throws Exception {
        MvcResult result = mockMvc.perform(post(path)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private JsonNode getJson(String token, String path) throws Exception {
        MvcResult result = mockMvc.perform(get(path)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", password
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data")
                .path("tokenValue")
                .asText();
    }

    private record BusinessFixture(
            long warehouseId,
            long locationId,
            long skuId,
            long supplierId
    ) {
    }
}
