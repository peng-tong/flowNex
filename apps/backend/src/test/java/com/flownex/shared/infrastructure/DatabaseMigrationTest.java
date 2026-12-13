package com.flownex.shared.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest(properties = {
        "spring.main.web-application-type=none",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class DatabaseMigrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void createsCoreTables() {
        assertThat(tableName("inv_stock")).isEqualTo("inv_stock");
        assertThat(tableName("oms_order")).isEqualTo("oms_order");
        assertThat(tableName("sys_outbox_event")).isEqualTo("sys_outbox_event");
    }

    @Test
    void rejectsAllocatedStockAboveOnHand() {
        long stockId = insertStock(1, 0);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                update inv_stock
                   set allocated_qty = 2
                 where id = ?
                """, stockId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsDuplicateChannelOrderIdentity() {
        String suffix = uniqueSuffix();
        long orgId = insertOrganization(suffix);
        String externalOrderNo = "EXT-" + suffix;

        insertOrder(orgId, "ORDER-A-" + suffix, externalOrderNo);

        assertThatThrownBy(() -> insertOrder(orgId, "ORDER-B-" + suffix, externalOrderNo))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private String tableName(String table) {
        return jdbcTemplate.queryForObject(
                "select to_regclass('public." + table + "')::text",
                String.class
        );
    }

    private long insertStock(long onHand, long allocated) {
        String suffix = uniqueSuffix();
        long organizationId = insertOrganization(suffix);
        long warehouseId = jdbcTemplate.queryForObject("""
                insert into md_warehouse (org_id, code, name, status)
                values (?, ?, 'Main warehouse', 'ACTIVE')
                returning id
                """, Long.class, organizationId, "WH-" + suffix);
        long locationId = jdbcTemplate.queryForObject("""
                insert into md_location (warehouse_id, code, name, status)
                values (?, ?, 'Pick location', 'ACTIVE')
                returning id
                """, Long.class, warehouseId, "LOC-" + suffix);
        long productId = jdbcTemplate.queryForObject("""
                insert into md_product (code, name, status)
                values (?, 'Test product', 'ACTIVE')
                returning id
                """, Long.class, "PROD-" + suffix);
        long skuId = jdbcTemplate.queryForObject("""
                insert into md_sku (product_id, code, name, barcode, unit, status)
                values (?, ?, 'Test SKU', ?, 'EA', 'ACTIVE')
                returning id
                """, Long.class, productId, "SKU-" + suffix, "BAR-" + suffix);

        return jdbcTemplate.queryForObject("""
                insert into inv_stock (sku_id, warehouse_id, location_id, on_hand_qty, allocated_qty)
                values (?, ?, ?, ?, ?)
                returning id
                """, Long.class, skuId, warehouseId, locationId, onHand, allocated);
    }

    private long insertOrganization(String suffix) {
        return jdbcTemplate.queryForObject("""
                insert into md_org (code, name, status)
                values (?, 'Test organization', 'ACTIVE')
                returning id
                """, Long.class, "ORG-" + suffix);
    }

    private void insertOrder(long organizationId, String orderNo, String externalOrderNo) {
        jdbcTemplate.update("""
                insert into oms_order (
                    order_no,
                    org_id,
                    channel_code,
                    external_order_no,
                    status,
                    source_type,
                    recipient_name,
                    recipient_phone,
                    shipping_address
                )
                values (?, ?, 'MANUAL', ?, 'PENDING_ALLOCATION', 'MANUAL', 'Test', '13800000000', 'Test address')
                """, orderNo, organizationId, externalOrderNo);
    }

    private String uniqueSuffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
