# FlowNex Backend Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Establish a buildable Spring Boot backend and implement the core inventory and order-state rules with TDD.

**Architecture:** Start with a single Spring Boot application under `apps/backend`. Keep business rules in framework-free domain classes so they can be tested without Docker, PostgreSQL, or RabbitMQ. Add web infrastructure only for a smoke endpoint in this batch.

**Tech Stack:** Java 21, Spring Boot 3.5.x, Maven, JUnit 5, AssertJ.

**Spec:** `iterations/iteration-001/v0.1.0/technical.md`

## Global Constraints

- Backend package root is `com.flownex`.
- Java source and target release is 21.
- Business quantities are positive integers represented by `long`.
- Stock must never become negative.
- Available stock equals on-hand stock minus allocated stock.
- Core stock operations must fail atomically when demand exceeds availability.
- The first batch must not depend on PostgreSQL, RabbitMQ, Redis, or Docker to run unit tests.
- Every production behavior must have a test that was watched failing first.

---

### Task 1: Create the Spring Boot backend skeleton

**Files:**
- Create: `.gitignore`
- Create: `apps/backend/pom.xml`
- Create: `apps/backend/src/main/java/com/flownex/FlowNexApplication.java`
- Create: `apps/backend/src/main/java/com/flownex/shared/api/SystemController.java`
- Create: `apps/backend/src/main/resources/application.yml`
- Create: `apps/backend/src/test/java/com/flownex/shared/api/SystemControllerTest.java`

**Interfaces:**
- Consumes: None.
- Produces: `FlowNexApplication.main(String[])`; `GET /api/v1/system/ping`.

- [ ] **Step 1: Write the failing smoke endpoint test**

```java
package com.flownex.shared.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SystemController.class)
class SystemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void returnsServiceStatus() throws Exception {
        mockMvc.perform(get("/api/v1/system/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("flownex-api"));
    }
}
```

- [ ] **Step 2: Run the test and verify RED**

Run: `mvn -f apps/backend/pom.xml -Dtest=SystemControllerTest test`

Expected: FAIL because the backend project and `SystemController` do not exist.

- [ ] **Step 3: Create the minimum build and controller**

Create `pom.xml` with Spring Boot 3.5.x, Java 21, `spring-boot-starter-web`, `spring-boot-starter-validation`, and `spring-boot-starter-test`.

Create a controller returning:

```java
return Map.of("status", "UP", "service", "flownex-api");
```

- [ ] **Step 4: Run the test and verify GREEN**

Run: `mvn -f apps/backend/pom.xml -Dtest=SystemControllerTest test`

Expected: PASS with 1 test.

- [ ] **Step 5: Commit**

```bash
git add .gitignore apps/backend
git commit -m "chore: scaffold Spring Boot backend"
```

### Task 2: Enforce valid quantities and stock availability

**Files:**
- Create: `apps/backend/src/main/java/com/flownex/shared/domain/Quantity.java`
- Create: `apps/backend/src/main/java/com/flownex/inventory/domain/StockPosition.java`
- Create: `apps/backend/src/test/java/com/flownex/shared/domain/QuantityTest.java`
- Create: `apps/backend/src/test/java/com/flownex/inventory/domain/StockPositionTest.java`

**Interfaces:**
- Consumes: None.
- Produces: `Quantity.of(long)`; `StockPosition.of(long onHand, long allocated)`; `StockPosition.available()`; `StockPosition.reserve(long)`.

- [ ] **Step 1: Write failing quantity and stock tests**

```java
@Test
void rejectsZeroQuantity() {
    assertThatThrownBy(() -> Quantity.of(0))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("quantity must be positive");
}

@Test
void calculatesAvailableQuantity() {
    StockPosition position = StockPosition.of(10, 4);
    assertThat(position.available()).isEqualTo(6);
}

@Test
void reserveFailsWithoutChangingStock() {
    StockPosition position = StockPosition.of(10, 4);

    assertThatThrownBy(() -> position.reserve(7))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("insufficient available stock");
    assertThat(position).isEqualTo(StockPosition.of(10, 4));
}

@Test
void reserveReturnsNewPosition() {
    StockPosition position = StockPosition.of(10, 4);

    StockPosition reserved = position.reserve(6);

    assertThat(reserved.onHand()).isEqualTo(10);
    assertThat(reserved.allocated()).isEqualTo(10);
    assertThat(reserved.available()).isZero();
}
```

- [ ] **Step 2: Run tests and verify RED**

Run: `mvn -f apps/backend/pom.xml -Dtest=QuantityTest,StockPositionTest test`

Expected: compilation failure because the domain types do not exist.

- [ ] **Step 3: Implement immutable value objects**

`Quantity` rejects values less than or equal to zero. `StockPosition` rejects negative on-hand or allocated values and values where allocated exceeds on-hand. `reserve` returns a new instance and rejects demand greater than available.

- [ ] **Step 4: Run tests and verify GREEN**

Run: `mvn -f apps/backend/pom.xml -Dtest=QuantityTest,StockPositionTest test`

Expected: PASS with 5 tests.

- [ ] **Step 5: Commit**

```bash
git add apps/backend/src/main/java/com/flownex/shared/domain apps/backend/src/main/java/com/flownex/inventory/domain apps/backend/src/test/java/com/flownex/shared/domain apps/backend/src/test/java/com/flownex/inventory/domain
git commit -m "feat: enforce stock quantity invariants"
```

### Task 3: Allocate stock deterministically across locations

**Files:**
- Create: `apps/backend/src/main/java/com/flownex/inventory/domain/StockCandidate.java`
- Create: `apps/backend/src/main/java/com/flownex/inventory/domain/StockAllocation.java`
- Create: `apps/backend/src/main/java/com/flownex/inventory/domain/StockAllocationPolicy.java`
- Create: `apps/backend/src/test/java/com/flownex/inventory/domain/StockAllocationPolicyTest.java`

**Interfaces:**
- Produces: `StockAllocationPolicy.allocate(List<StockCandidate>, long)` returning `List<StockAllocation>`.
- `StockCandidate(long locationId, long availableQuantity)`.
- `StockAllocation(long locationId, long quantity)`.

- [ ] **Step 1: Write failing allocation tests**

```java
@Test
void allocatesAcrossLocationsInIdOrder() {
    List<StockCandidate> candidates = List.of(
            new StockCandidate(20L, 3),
            new StockCandidate(10L, 2)
    );

    List<StockAllocation> result = service.allocate(candidates, 4);

    assertThat(result).containsExactly(
            new StockAllocation(10L, 2),
            new StockAllocation(20L, 2)
    );
}

@Test
void rejectsDemandWhenTotalStockIsInsufficient() {
    List<StockCandidate> candidates = List.of(new StockCandidate(10L, 2));

    assertThatThrownBy(() -> service.allocate(candidates, 3))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("insufficient available stock");
}
```

- [ ] **Step 2: Run test and verify RED**

Run: `mvn -f apps/backend/pom.xml -Dtest=StockAllocationPolicyTest test`

Expected: compilation failure because allocation domain types do not exist.

- [ ] **Step 3: Implement deterministic allocation**

Sort candidates by location ID, allocate from each until demand is met, return only positive allocations, and throw before returning partial allocations when total availability is insufficient.

- [ ] **Step 4: Run test and verify GREEN**

Run: `mvn -f apps/backend/pom.xml -Dtest=StockAllocationPolicyTest test`

Expected: PASS with 2 tests.

- [ ] **Step 5: Commit**

```bash
git add apps/backend/src/main/java/com/flownex/inventory/domain apps/backend/src/test/java/com/flownex/inventory/domain
git commit -m "feat: allocate stock across locations"
```

### Task 4: Enforce order state transitions

**Files:**
- Create: `apps/backend/src/main/java/com/flownex/order/domain/OrderStatus.java`
- Create: `apps/backend/src/main/java/com/flownex/order/domain/OrderStatePolicy.java`
- Create: `apps/backend/src/test/java/com/flownex/order/domain/OrderStatePolicyTest.java`

**Interfaces:**
- Produces: `OrderStatus`; `OrderStatePolicy.canCancel(OrderStatus)`; `OrderStatePolicy.canStartPicking(OrderStatus)`; `OrderStatePolicy.afterPickingStarted(OrderStatus)`.

- [ ] **Step 1: Write failing state tests**

```java
@Test
void canCancelOnlyBeforePicking() {
    assertThat(policy.canCancel(OrderStatus.PENDING_ALLOCATION)).isTrue();
    assertThat(policy.canCancel(OrderStatus.ALLOCATED)).isTrue();
    assertThat(policy.canCancel(OrderStatus.PICKING)).isFalse();
}

@Test
void startsPickingOnlyFromAllocated() {
    assertThat(policy.afterPickingStarted(OrderStatus.PICKING))
            .isEqualTo(OrderStatus.PICKING);
    assertThatThrownBy(() -> policy.afterPickingStarted(OrderStatus.PENDING_ALLOCATION))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("order must be allocated before picking");
}
```

- [ ] **Step 2: Run test and verify RED**

Run: `mvn -f apps/backend/pom.xml -Dtest=OrderStatePolicyTest test`

Expected: compilation failure because order state types do not exist.

- [ ] **Step 3: Implement order state policy**

Support `PENDING_ALLOCATION`, `ALLOCATED`, `PICKING`, `PICKED`, `SHIPPED`, and `CANCELLED`. Allow cancellation only in pending-allocation or allocated states. Allow picking only from allocated.

- [ ] **Step 4: Run test and verify GREEN**

Run: `mvn -f apps/backend/pom.xml -Dtest=OrderStatePolicyTest test`

Expected: PASS with 2 tests.

- [ ] **Step 5: Commit**

```bash
git add apps/backend/src/main/java/com/flownex/order/domain apps/backend/src/test/java/com/flownex/order/domain
git commit -m "feat: enforce order state transitions"
```

### Task 5: Validate purchase receiving quantities

**Files:**
- Create: `apps/backend/src/main/java/com/flownex/procurement/domain/PurchaseReceiptPolicy.java`
- Create: `apps/backend/src/test/java/com/flownex/procurement/domain/PurchaseReceiptPolicyTest.java`

**Interfaces:**
- Produces: `PurchaseReceiptPolicy.receive(long ordered, long alreadyReceived, long receiving)` returning cumulative received quantity.

- [ ] **Step 1: Write failing receiving tests**

```java
@Test
void permitsPartialReceipt() {
    long result = policy.receive(10, 4, 3);
    assertThat(result).isEqualTo(7);
}

@Test
void rejectsReceiptAboveRemainingQuantity() {
    assertThatThrownBy(() -> policy.receive(10, 9, 2))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("receipt exceeds ordered quantity");
}
```

- [ ] **Step 2: Run test and verify RED**

Run: `mvn -f apps/backend/pom.xml -Dtest=PurchaseReceiptPolicyTest test`

Expected: compilation failure because `PurchaseReceiptPolicy` does not exist.

- [ ] **Step 3: Implement the policy**

Reject negative quantities and any cumulative receipt greater than the ordered quantity. Returning exactly the ordered quantity is valid.

- [ ] **Step 4: Run test and verify GREEN**

Run: `mvn -f apps/backend/pom.xml -Dtest=PurchaseReceiptPolicyTest test`

Expected: PASS with 2 tests.

- [ ] **Step 5: Commit**

```bash
git add apps/backend/src/main/java/com/flownex/procurement/domain apps/backend/src/test/java/com/flownex/procurement/domain
git commit -m "feat: validate purchase receipts"
```

### Task 6: Verify the foundation batch

**Files:**
- Modify: `iterations/iteration-001/README.md`

**Interfaces:**
- Consumes: All prior tasks.
- Produces: A verified backend foundation and an updated iteration status.

- [ ] **Step 1: Run all backend tests**

Run: `mvn -f apps/backend/pom.xml test`

Expected: PASS with zero failures.

- [ ] **Step 2: Run the backend package build**

Run: `mvn -f apps/backend/pom.xml -DskipTests package`

Expected: exit code 0 and a runnable JAR under `apps/backend/target`.

- [ ] **Step 3: Update iteration progress**

Record that the backend foundation and core domain rules are implemented. Keep Docker-dependent integration tests marked as pending because the local Docker engine is being repaired by the user.

- [ ] **Step 4: Commit**

```bash
git add iterations/iteration-001/README.md
git commit -m "docs: record backend foundation progress"
```
