# FlowNex Authentication Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a working login, logout, current-user API, role lookup, default administrator bootstrap, and API authentication guard for FlowNex v0.1.0.

**Architecture:** Use Sa-Token with Redis-backed sessions and BCrypt password hashes. Keep authentication orchestration in `com.flownex.auth.application`, persistence in `com.flownex.auth.infrastructure`, HTTP contracts in `com.flownex.auth.api`, and cross-cutting errors/tracing in `com.flownex.shared`. Verify the real behavior against PostgreSQL and Redis from Testcontainers.

**Tech Stack:** Java 21, Spring Boot 3.5.6, Sa-Token 1.46.0, Spring Security Crypto, Redis 7.4, MyBatis annotations, PostgreSQL 17, Testcontainers 2.0.2, JUnit 5, MockMvc.

**Spec:** `iterations/iteration-001/v0.1.0/technical.md`

## Global Constraints

- API prefix is `/api/v1`.
- Login request is `POST /api/v1/auth/login` with username and password.
- Logout request is `POST /api/v1/auth/logout`.
- Current-user request is `GET /api/v1/auth/me`.
- Tokens use the `Authorization: Bearer <token>` format.
- Passwords are stored only as BCrypt hashes.
- Disabled users cannot log in.
- Unauthenticated protected API calls return HTTP 401 with a stable error code.
- Invalid credentials return the same message whether the username exists or not.
- Successful responses use a `data` envelope.
- Error responses contain `code`, `message`, `fieldErrors`, and `traceId`.
- Redis stores Sa-Token sessions; PostgreSQL stores users, roles, and permissions.
- Tests must run against PostgreSQL and Redis containers, not H2 or mocks.
- Every production behavior must have a test that was watched failing first.

---

### Task 1: Establish the authentication integration test harness

**Files:**
- Modify: `apps/backend/pom.xml`
- Create: `apps/backend/src/test/java/com/flownex/auth/AuthenticationFlowTest.java`

**Interfaces:**
- Consumes: Existing Flyway schema and default Spring Boot application.
- Produces: A Spring Boot test context connected to PostgreSQL 17 and Redis 7.4, reusable by later authenticated integration tests.

- [ ] **Step 1: Write the first failing authentication test**

Create a Testcontainers test asserting that invalid credentials receive HTTP 401:

```java
@Test
void rejectsInvalidCredentials() throws Exception {
    mockMvc.perform(post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"username":"admin","password":"wrong-password"}
                            """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("AUTH_INVALID_CREDENTIALS"));
}
```

Configure PostgreSQL with `@ServiceConnection` and Redis with `@DynamicPropertySource`.

- [ ] **Step 2: Run the test and verify RED**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml -Dtest=AuthenticationFlowTest test`

Expected: compilation fails because the auth endpoint and response contract do not exist.

- [ ] **Step 3: Add dependencies needed by the test**

Add:

```xml
<dependency>
    <groupId>cn.dev33</groupId>
    <artifactId>sa-token-spring-boot3-starter</artifactId>
    <version>1.46.0</version>
</dependency>
<dependency>
    <groupId>cn.dev33</groupId>
    <artifactId>sa-token-redis-jackson</artifactId>
    <version>1.46.0</version>
</dependency>
<dependency>
    <groupId>org.springframework.security</groupId>
    <artifactId>spring-security-crypto</artifactId>
</dependency>
```

- [ ] **Step 4: Run the test again and verify it fails for the missing endpoint**

Expected: application context starts with PostgreSQL and Redis, then fails because `/api/v1/auth/login` is missing.

---

### Task 2: Implement password lookup and safe credential failure

**Files:**
- Create: `apps/backend/src/main/java/com/flownex/auth/api/LoginRequest.java`
- Create: `apps/backend/src/main/java/com/flownex/auth/api/AuthController.java`
- Create: `apps/backend/src/main/java/com/flownex/auth/application/AuthService.java`
- Create: `apps/backend/src/main/java/com/flownex/auth/application/InvalidCredentialsException.java`
- Create: `apps/backend/src/main/java/com/flownex/auth/domain/AuthUser.java`
- Create: `apps/backend/src/main/java/com/flownex/auth/infrastructure/AuthUserMapper.java`
- Create: `apps/backend/src/main/java/com/flownex/shared/api/ApiError.java`
- Create: `apps/backend/src/main/java/com/flownex/shared/api/GlobalExceptionHandler.java`
- Create: `apps/backend/src/main/java/com/flownex/shared/config/SecurityConfiguration.java`
- Create: `apps/backend/src/main/resources/db/migration/V2__seed_security_reference_data.sql`

**Interfaces:**
- Produces: `AuthUserMapper.findByUsername(String)`; `AuthService.login(LoginRequest)`; `POST /api/v1/auth/login`; `BCryptPasswordEncoder` bean; ADMIN, PURCHASER, WAREHOUSE_OPERATOR roles and permissions.

- [ ] **Step 1: Make the invalid-credential test pass**

Implement login so that unknown, inactive, or wrong-password users all throw `InvalidCredentialsException`; map it to HTTP 401 and code `AUTH_INVALID_CREDENTIALS`.

- [ ] **Step 2: Run the focused test and verify GREEN**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml -Dtest=AuthenticationFlowTest#rejectsInvalidCredentials test`

Expected: PASS.

- [ ] **Step 3: Add a valid-login test**

Assert that an active bootstrapped admin can log in and receives a non-empty bearer token:

```java
mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"admin","password":"test-admin-password"}
                        """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.tokenName").value("Authorization"))
        .andExpect(jsonPath("$.data.tokenValue").isNotEmpty());
```

- [ ] **Step 4: Run the new valid-login test and verify RED**

Expected: fail because no administrator has been bootstrapped.

---

### Task 3: Bootstrap the initial administrator

**Files:**
- Create: `apps/backend/src/main/java/com/flownex/auth/application/AdminBootstrap.java`
- Create: `apps/backend/src/main/java/com/flownex/auth/application/BootstrapAdminProperties.java`
- Modify: `apps/backend/src/main/java/com/flownex/FlowNexApplication.java`
- Modify: `apps/backend/src/main/resources/application.yml`
- Modify: `apps/backend/src/test/java/com/flownex/auth/AuthenticationFlowTest.java`

**Interfaces:**
- Produces: An idempotent bootstrap that creates `${FLOWNEX_ADMIN_USERNAME:admin}` with `${FLOWNEX_ADMIN_PASSWORD:flownex_dev_admin}` and assigns the `ADMIN` role.

- [ ] **Step 1: Run the valid-login test and confirm it fails for missing admin data**

Expected: HTTP 401 because the seeded admin does not exist.

- [ ] **Step 2: Implement idempotent admin bootstrap**

At startup, insert the configured user only when absent, hash the password with BCrypt, and assign the `ADMIN` role. Re-running bootstrap must not create duplicates.

- [ ] **Step 3: Add a bootstrap idempotency assertion**

Run bootstrap again from the test and assert exactly one user exists with username `admin`.

- [ ] **Step 4: Run the focused tests and verify GREEN**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml -Dtest=AuthenticationFlowTest#rejectsInvalidCredentials+returnsTokenForBootstrappedAdmin+bootstrapsAdminOnlyOnce test`

Expected: PASS.

---

### Task 4: Add current-user, logout, and route protection

**Files:**
- Create: `apps/backend/src/main/java/com/flownex/auth/api/CurrentUserResponse.java`
- Create: `apps/backend/src/main/java/com/flownex/auth/api/LoginResponse.java`
- Create: `apps/backend/src/main/java/com/flownex/auth/application/AuthService.java`
- Create: `apps/backend/src/main/java/com/flownex/auth/infrastructure/AuthUserMapper.java`
- Create: `apps/backend/src/main/java/com/flownex/shared/config/SaTokenConfiguration.java`
- Modify: `apps/backend/src/main/java/com/flownex/shared/api/GlobalExceptionHandler.java`
- Modify: `apps/backend/src/test/java/com/flownex/auth/AuthenticationFlowTest.java`

**Interfaces:**
- Produces: `GET /api/v1/auth/me`; `POST /api/v1/auth/logout`; protected `/api/v1/**` routes except login and ping; 401 mapping for `NotLoginException`.

- [ ] **Step 1: Write failing tests for unauthenticated access and current-user lookup**

Cover:

- `GET /api/v1/auth/me` without a token returns 401.
- Login followed by `GET /api/v1/auth/me` returns username, display name, ADMIN role, and permissions.

- [ ] **Step 2: Run the tests and verify RED**

Expected: `/auth/me` is missing and protected routes are not guarded.

- [ ] **Step 3: Implement Sa-Token route guard and current-user lookup**

Call `StpUtil.checkLogin()` for `/api/v1/**`, excluding login and system ping. Return authenticated user data from PostgreSQL.

- [ ] **Step 4: Run the focused tests and verify GREEN**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml -Dtest=AuthenticationFlowTest#unauthenticatedCurrentUserIsRejected+returnsCurrentUserAfterLogin test`

Expected: PASS.

- [ ] **Step 5: Write the failing logout test**

Log in, call logout with the bearer token, then call `/auth/me` with the same token and expect 401.

- [ ] **Step 6: Implement logout and verify GREEN**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml -Dtest=AuthenticationFlowTest#logoutInvalidatesSession test`

Expected: PASS.

---

### Task 5: Complete error, trace, and disabled-user contracts

**Files:**
- Create: `apps/backend/src/main/java/com/flownex/shared/api/ApiResponse.java`
- Create: `apps/backend/src/main/java/com/flownex/shared/api/FieldErrorItem.java`
- Create: `apps/backend/src/main/java/com/flownex/shared/api/TraceIdFilter.java`
- Modify: `apps/backend/src/main/java/com/flownex/shared/api/GlobalExceptionHandler.java`
- Modify: `apps/backend/src/test/java/com/flownex/auth/AuthenticationFlowTest.java`

**Interfaces:**
- Produces: `{ "data": ... }` success envelopes; stable validation errors with field names; `X-Trace-Id` echoed or generated; disabled users rejected with `AUTH_INVALID_CREDENTIALS`.

- [ ] **Step 1: Add failing validation, trace, and disabled-user tests**

Assert:

- blank username returns 400 with `fieldErrors[0].field = "username"`;
- response contains a non-empty `traceId` and `X-Trace-Id`;
- an inactive user with the correct password cannot log in.

- [ ] **Step 2: Run the tests and verify RED**

Expected: response envelope, trace handling, or disabled-user behavior is missing.

- [ ] **Step 3: Implement the remaining response and trace contracts**

Return 400 for request validation failures, 401 for authentication failures, and always include a trace ID in errors.

- [ ] **Step 4: Run the focused tests and verify GREEN**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml -Dtest=AuthenticationFlowTest test`

Expected: PASS with all authentication scenarios.

---

### Task 6: Verify regression and document progress

**Files:**
- Modify: `iterations/iteration-001/README.md`
- Modify: `.env.example`

**Interfaces:**
- Consumes: All authentication tasks.
- Produces: Verified backend build and documented bootstrap credentials.

- [ ] **Step 1: Run all backend tests**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml test`

Expected: PASS with zero failures.

- [ ] **Step 2: Package the backend**

Run: `scripts\mvn.ps1 -f apps/backend/pom.xml -DskipTests package`

Expected: BUILD SUCCESS.

- [ ] **Step 3: Update environment example and iteration progress**

Add `FLOWNEX_ADMIN_USERNAME` and `FLOWNEX_ADMIN_PASSWORD`; record that authentication foundation is complete and that UI login and master-data CRUD remain pending.
