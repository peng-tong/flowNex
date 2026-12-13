# FlowNex Database Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add PostgreSQL, Flyway, MyBatis Plus, local infrastructure, and a tested v0.1.0 schema.

**Architecture:** Keep one PostgreSQL database for the modular monolith. Flyway owns schema changes. Testcontainers verifies migrations and database constraints against the real PostgreSQL engine.

**Tech Stack:** PostgreSQL 17, Flyway, MyBatis Plus, Spring JDBC, Testcontainers, Docker Compose.

**Spec:** `iterations/iteration-001/v0.1.0/technical.md`

## Global Constraints

- Use PostgreSQL, not H2, for integration tests.
- Business quantities are integer `BIGINT` values.
- Stock constraints must reject negative or over-allocated rows at the database boundary.
- Order channel and external number must be unique as a pair.
- No financial ledger tables are needed in this iteration.
- Docker Compose is for local development and single-machine deployment.

---

### Task 1: Add persistence dependencies and local infrastructure

**Files:**
- Modify: `apps/backend/pom.xml`
- Modify: `apps/backend/src/main/resources/application.yml`
- Create: `apps/compose.yml`
- Create: `.env.example`

**Interfaces:**
- Produces: local PostgreSQL on `localhost:5432`, Redis on `localhost:6379`, RabbitMQ AMQP on `localhost:5672`; Spring datasource configured through environment variables.

- [ ] **Step 1: Add dependencies for MyBatis Plus, Flyway, PostgreSQL, and Testcontainers**

- [ ] **Step 2: Configure datasource and Flyway in `application.yml`**

Use environment-variable defaults:

```yaml
spring:
  datasource:
    url: ${FLOWNEX_DB_URL:jdbc:postgresql://localhost:5432/flownex}
    username: ${FLOWNEX_DB_USER:flownex}
    password: ${FLOWNEX_DB_PASSWORD:flownex_dev}
  flyway:
    enabled: true
```

- [ ] **Step 3: Add Docker Compose services and health checks**

- [ ] **Step 4: Start the data services**

Run: `docker compose -f apps/compose.yml up -d postgres redis rabbitmq`

Expected: all three services become healthy.

- [ ] **Step 5: Confirm service health**

Run: `docker compose -f apps/compose.yml ps`

Expected: PostgreSQL, Redis, and RabbitMQ show `healthy`.

### Task 2: Write the failing PostgreSQL migration test

**Files:**
- Create: `apps/backend/src/test/java/com/flownex/shared/infrastructure/DatabaseMigrationTest.java`

**Interfaces:**
- Consumes: Configured Testcontainers PostgreSQL and Flyway migrations.
- Produces: Verification that core tables and critical constraints exist.

- [ ] **Step 1: Write tests for schema presence**

```java
@Test
void createsCoreInventoryTable() {
    assertThat(jdbcTemplate.queryForObject(
            "select to_regclass('public.inv_stock')::text",
            String.class
    )).isEqualTo("inv_stock");
}
```

- [ ] **Step 2: Write tests for stock and order constraints**

Create one organization, warehouse, location, product, SKU, and stock row, then verify:

```java
assertThatThrownBy(() -> jdbcTemplate.update("""
        update inv_stock
           set allocated_qty = 2
         where id = ?
        """, stockId))
        .isInstanceOf(DataIntegrityViolationException.class);
```

Also insert two orders with the same `channel_code + external_order_no` and expect the second insert to fail.

- [ ] **Step 3: Run the test and verify RED**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml -Dtest=DatabaseMigrationTest test`

Expected: FAIL because Flyway migrations and the tables do not exist.

### Task 3: Add the v0.1.0 Flyway schema

**Files:**
- Create: `apps/backend/src/main/resources/db/migration/V1__create_core_schema.sql`

**Interfaces:**
- Produces: Tables for authentication, master data, procurement, inventory, orders, fulfillment, outbox, consumed messages, and audit logs.

- [ ] **Step 1: Create authentication and master-data tables**

Create users, roles, permissions, organizations, warehouses, locations, products, SKUs, and suppliers. Add unique indexes and foreign keys.

- [ ] **Step 2: Create procurement and inventory tables**

Create purchase orders, purchase-order lines, receipts, receipt lines, stock, stock ledger, and inventory adjustments.

- [ ] **Step 3: Add stock constraints**

```sql
constraint ck_inv_stock_on_hand_non_negative check (on_hand_qty >= 0),
constraint ck_inv_stock_allocated_non_negative check (allocated_qty >= 0),
constraint ck_inv_stock_allocated_not_above_on_hand check (allocated_qty <= on_hand_qty)
```

- [ ] **Step 4: Create order, fulfillment, outbox, consumed-message, and audit tables**

Add the unique order identity `channel_code + external_order_no`, unique shipment per order, tracking-number uniqueness, and message idempotency constraints.

- [ ] **Step 5: Run the database tests and verify GREEN**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml -Dtest=DatabaseMigrationTest test`

Expected: PASS with all migration and constraint tests.

### Task 4: Verify the full backend suite and package

**Files:**
- Modify: `iterations/iteration-001/README.md`

**Interfaces:**
- Consumes: All backend foundation and database tasks.
- Produces: Verified build and recorded progress.

- [ ] **Step 1: Run all backend tests**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml test`

Expected: PASS with zero failures.

- [ ] **Step 2: Build the executable JAR**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml -DskipTests package`

Expected: BUILD SUCCESS.

- [ ] **Step 3: Record progress and pending work**

Record completed database foundations and leave MySQL/H2 out of scope. Record frontend and authentication modules as pending.
