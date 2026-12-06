package com.savyint.ob.tpp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.savyint.ob.tpp.auth.AuthSessionRepository;
import com.savyint.ob.tpp.role.Permission;
import com.savyint.ob.tpp.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Testcontainers
class CmsIntegrationTest {
    private static final String PASSWORD = UUID.randomUUID().toString();
    private static final String ADMIN_PASSWORD = UUID.randomUUID().toString();
    private static final String ADMIN = "learning_admin";
    private static final String ADMIN_ROLE = "00000000-0000-0000-0000-000000000001";
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("cms_test").withUsername("cms_test")
            .withPassword(UUID.randomUUID().toString());

    @DynamicPropertySource
    static void configuration(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("cms.security.jwt-secret", () -> UUID.randomUUID() + "-" + UUID.randomUUID());
        registry.add("cms.bootstrap.username", () -> ADMIN);
        registry.add("cms.bootstrap.email", () -> "admin@example.test");
        registry.add("cms.bootstrap.password", () -> ADMIN_PASSWORD);
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired AuthSessionRepository sessions;

    @Test
    void registrationIsNormalizedMemberOnlyAndDoesNotExposePassword() throws Exception {
        String username = unique();
        var request = new HashMap<String, Object>(registration(username.toUpperCase(Locale.ROOT)));
        request.put("roleIds", List.of(ADMIN_ROLE));
        request.put("status", "ACTIVE");
        var response = send(post("/api/v1/auth/register"), request, 201);
        assertThat(response.at("/data/username").asText()).isEqualTo(username);
        assertThat(response.at("/data/roles").toString()).contains("MEMBER").doesNotContain("ADMIN");
        assertThat(response.at("/data/permissions").size()).isZero();
        assertThat(response.at("/data").has("passwordHash")).isFalse();
        var stored = users.findByUsername(username).orElseThrow();
        assertThat(stored.getPasswordHash()).startsWith("$2").isNotEqualTo(PASSWORD);
        send(post("/api/v1/auth/register"), registration(username), 409);
        String access = login(username, PASSWORD).at("/data/accessToken").asText();
        mvc.perform(get("/api/v1/account/me").header("Authorization", bearer(access)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.username").value(username));
        mvc.perform(get("/api/v1/users").header("Authorization", bearer(access))).andExpect(status().isForbidden());
    }

    @Test
    void authenticationAndInputErrorsUseJsonWithoutEchoingSensitiveValues() throws Exception {
        mvc.perform(get("/api/v1/account/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/api/v1/account/me").header("Authorization", "Bearer malformed"))
                .andExpect(status().isUnauthorized());
        var invalid = registration(unique());
        invalid.put("email", "not-an-email");
        invalid.put("password", "short");
        var result = send(post("/api/v1/auth/register"), invalid, 400);
        assertThat(result.at("/errors/email").isTextual()).isTrue();
        assertThat(result.toString()).doesNotContain("not-an-email", "short");
        send(post("/api/v1/auth/login"), Map.of("username", unique(), "password", PASSWORD), 401);
    }

    @Test
    void refreshRotatesOnceAndLogoutImmediatelyRevokesBothTokens() throws Exception {
        String name = register();
        var first = login(name, PASSWORD).get("data");
        String refresh = first.get("refreshToken").asText();
        var rotated = send(post("/api/v1/auth/refresh"), Map.of("refreshToken", refresh), 200).get("data");
        assertThat(rotated.get("refreshToken").asText()).isNotEqualTo(refresh);
        send(post("/api/v1/auth/refresh"), Map.of("refreshToken", refresh), 401);
        send(post("/api/v1/auth/logout").header("Authorization", bearer(rotated.get("accessToken").asText())), Map.of(), 200);
        mvc.perform(get("/api/v1/account/me").header("Authorization", bearer(first.get("accessToken").asText())))
                .andExpect(status().isUnauthorized());
        send(post("/api/v1/auth/refresh"), Map.of("refreshToken", rotated.get("refreshToken").asText()), 401);
        assertThat(sessions.findAll().stream().map(s -> s.getRefreshHash()))
                .allMatch(hash -> hash.matches("[0-9a-f]{64}")).doesNotContain(refresh);
    }

    @Test
    void concurrentRefreshHasOnlyOneSuccessfulConsumer() throws Exception {
        var tokens = login(register(), PASSWORD).get("data");
        String refresh = tokens.get("refreshToken").asText();
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            Callable<Integer> call = () -> {
                start.await();
                return mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("refreshToken", refresh))))
                        .andReturn().getResponse().getStatus();
            };
            var a = executor.submit(call);
            var b = executor.submit(call);
            start.countDown();
            assertThat(List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 401);
        }
    }

    @Test
    void fiveFailedLoginsLockTemporarilyAndCounterCommits() throws Exception {
        String name = register();
        for (int i = 0; i < 5; i++) {
            send(post("/api/v1/auth/login"), Map.of("username", name, "password", "wrong-password"), 401);
        }
        var stored = users.findByUsername(name).orElseThrow();
        assertThat(stored.getFailedLoginAttempts()).isEqualTo(5);
        assertThat(stored.getLockedUntil()).isAfter(Instant.now());
        send(post("/api/v1/auth/login"), Map.of("username", name, "password", PASSWORD), 401);
        stored.setLockedUntil(Instant.now().minusSeconds(1));
        users.saveAndFlush(stored);
        login(name, PASSWORD);
        assertThat(users.findByUsername(name).orElseThrow().getFailedLoginAttempts()).isZero();
    }

    @Test
    void changePasswordInvalidatesAllSessionsAndRequiresTheCurrentPassword() throws Exception {
        String name = register();
        var a = login(name, PASSWORD).get("data");
        var b = login(name, PASSWORD).get("data");
        String access = a.get("accessToken").asText();
        String replacement = UUID.randomUUID().toString();
        send(put("/api/v1/account/me/password").header("Authorization", bearer(access)),
                Map.of("currentPassword", "incorrect", "newPassword", replacement), 401);
        send(put("/api/v1/account/me/password").header("Authorization", bearer(access)),
                Map.of("currentPassword", PASSWORD, "newPassword", replacement), 200);
        for (var token : List.of(a, b)) {
            mvc.perform(get("/api/v1/account/me").header("Authorization", bearer(token.get("accessToken").asText())))
                    .andExpect(status().isUnauthorized());
            send(post("/api/v1/auth/refresh"), Map.of("refreshToken", token.get("refreshToken").asText()), 401);
        }
        login(name, replacement);
    }

    @Test
    void selfProfileCannotChangeUsernameStatusOrRoles() throws Exception {
        String name = register();
        String token = login(name, PASSWORD).at("/data/accessToken").asText();
        var request = new HashMap<String, Object>();
        request.put("email", name + "_updated@example.test");
        request.put("fullName", "Updated Name");
        request.put("phone", "0123456789");
        request.put("address", "Learning CMS");
        request.put("username", "hijacked");
        request.put("roleIds", List.of(ADMIN_ROLE));
        request.put("status", "LOCKED");
        var result = send(put("/api/v1/account/me").header("Authorization", bearer(token)), request, 200).get("data");
        assertThat(result.get("username").asText()).isEqualTo(name);
        assertThat(result.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(result.get("roles").toString()).contains("MEMBER").doesNotContain("ADMIN");
        assertThat(result.get("fullName").asText()).isEqualTo("Updated Name");
    }

    @Test
    void adminUserCrudFilteringAndAccountLockRevokeOldTokens() throws Exception {
        String admin = adminToken();
        String name = unique();
        var body = registration(name);
        body.put("roleIds", List.of());
        var user = send(post("/api/v1/users").header("Authorization", bearer(admin)), body, 201).get("data");
        String id = user.get("id").asText();
        var tokens = login(name, PASSWORD).get("data");
        mvc.perform(get("/api/v1/users").param("keyword", name).param("size", "1")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(id));
        mvc.perform(get("/api/v1/users").param("size", "101").header("Authorization", bearer(admin)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/users").param("sort", "passwordHash").header("Authorization", bearer(admin)))
                .andExpect(status().isBadRequest());
        var update = Map.of("email", name + "@example.test", "fullName", "Locked User", "status", "LOCKED");
        send(put("/api/v1/users/" + id).header("Authorization", bearer(admin)), update, 200);
        mvc.perform(get("/api/v1/account/me").header("Authorization", bearer(tokens.get("accessToken").asText())))
                .andExpect(status().isUnauthorized());
        send(post("/api/v1/auth/refresh"), Map.of("refreshToken", tokens.get("refreshToken").asText()), 401);
        send(put("/api/v1/users/" + id).header("Authorization", bearer(admin)),
                Map.of("email", name + "@example.test", "fullName", "Unlocked User", "status", "ACTIVE"), 200);
        mvc.perform(get("/api/v1/account/me").header("Authorization", bearer(tokens.get("accessToken").asText())))
                .andExpect(status().isUnauthorized());
        String fresh = login(name, PASSWORD).at("/data/accessToken").asText();
        send(delete("/api/v1/users/" + id).header("Authorization", bearer(admin)), Map.of(), 200);
        mvc.perform(get("/api/v1/users/" + id).header("Authorization", bearer(admin))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/account/me").header("Authorization", bearer(fresh))).andExpect(status().isUnauthorized());
        send(post("/api/v1/auth/register"), registration(name), 409);
    }

    @Test
    void roleCrudAndPermissionChangesApplyToExistingAccessTokens() throws Exception {
        String admin = adminToken();
        String name = register();
        String id = users.findByUsername(name).orElseThrow().getId();
        String member = login(name, PASSWORD).at("/data/accessToken").asText();
        String code = "R_" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
        var body = Map.of("code", code, "name", "Read users", "permissions", List.of("USER_VIEW"));
        String roleId = send(post("/api/v1/roles").header("Authorization", bearer(admin)), body, 201)
                .at("/data/id").asText();
        send(put("/api/v1/users/" + id + "/roles").header("Authorization", bearer(admin)),
                Map.of("roleIds", List.of(roleId)), 200);
        mvc.perform(get("/api/v1/users").header("Authorization", bearer(member))).andExpect(status().isOk());
        send(delete("/api/v1/roles/" + roleId).header("Authorization", bearer(admin)), Map.of(), 409);
        send(put("/api/v1/roles/" + roleId).header("Authorization", bearer(admin)),
                Map.of("code", code, "name", "No user access", "permissions", List.of()), 200);
        mvc.perform(get("/api/v1/users").header("Authorization", bearer(member))).andExpect(status().isForbidden());
        send(put("/api/v1/users/" + id + "/roles").header("Authorization", bearer(admin)), Map.of("roleIds", List.of()), 200);
        send(delete("/api/v1/roles/" + roleId).header("Authorization", bearer(admin)), Map.of(), 200);
        mvc.perform(get("/api/v1/roles/" + roleId).header("Authorization", bearer(admin))).andExpect(status().isNotFound());
        var permissions = send(get("/api/v1/roles/permissions").header("Authorization", bearer(admin)), null, 200);
        assertThat(permissions.get("data").size()).isEqualTo(Permission.values().length);
    }

    @Test
    void protectedSystemRolesSelfDeletionAndSelfRoleReplacementAreRejected() throws Exception {
        String admin = adminToken();
        String id = users.findByUsername(ADMIN).orElseThrow().getId();
        send(delete("/api/v1/users/" + id).header("Authorization", bearer(admin)), Map.of(), 409);
        send(put("/api/v1/users/" + id + "/roles").header("Authorization", bearer(admin)), Map.of("roleIds", List.of()), 409);
        send(delete("/api/v1/roles/" + ADMIN_ROLE).header("Authorization", bearer(admin)), Map.of(), 409);
        send(put("/api/v1/roles/" + ADMIN_ROLE).header("Authorization", bearer(admin)),
                Map.of("code", "ADMIN", "name", "Changed", "permissions", List.of()), 409);
    }

    @Test
    void delegatedManagerCannotGrantUnownedPermissionsOrAssignAdmin() throws Exception {
        String admin = adminToken();
        String managerName = register();
        String managerId = users.findByUsername(managerName).orElseThrow().getId();
        String roleCode = "M_" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
        String roleId = send(post("/api/v1/roles").header("Authorization", bearer(admin)),
                Map.of("code", roleCode, "name", "Delegated manager", "permissions", List.of("ROLE_CREATE", "USER_ROLE_ASSIGN")), 201)
                .at("/data/id").asText();
        send(put("/api/v1/users/" + managerId + "/roles").header("Authorization", bearer(admin)),
                Map.of("roleIds", List.of(roleId)), 200);
        String manager = login(managerName, PASSWORD).at("/data/accessToken").asText();
        send(post("/api/v1/roles").header("Authorization", bearer(manager)),
                Map.of("code", "BAD_ROLE", "name", "Escalation", "permissions", List.of("USER_DELETE")), 403);
        String targetName = register();
        String targetId = users.findByUsername(targetName).orElseThrow().getId();
        send(put("/api/v1/users/" + targetId + "/roles").header("Authorization", bearer(manager)),
                Map.of("roleIds", List.of(ADMIN_ROLE)), 403);
    }

    @Test
    void corsAllowsAngularAndDoesNotAllowUnknownOrigins() throws Exception {
        mvc.perform(options("/api/v1/users").header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
        mvc.perform(options("/api/v1/users").header("Origin", "https://untrusted.example")
                .header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden());
    }

    @Test
    void swaggerAndHealthAreAvailableAndOnlyCmsRoutesArePublished() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        var spec = send(get("/v3/api-docs"), null, 200);
        var paths = spec.get("paths").fieldNames();
        while (paths.hasNext()) {
            assertThat(paths.next()).matches("/api/v1/(auth|account|users|roles)(/.*)?");
        }
    }

    private String register() throws Exception {
        String name = unique();
        send(post("/api/v1/auth/register"), registration(name), 201);
        return name;
    }
    private Map<String, Object> registration(String username) {
        var result = new HashMap<String, Object>();
        result.put("username", username);
        result.put("email", username + "@example.test");
        result.put("password", PASSWORD);
        result.put("fullName", "Learning User");
        return result;
    }
    private JsonNode login(String username, String password) throws Exception {
        return send(post("/api/v1/auth/login"), Map.of("username", username, "password", password), 200);
    }
    private String adminToken() throws Exception { return login(ADMIN, ADMIN_PASSWORD).at("/data/accessToken").asText(); }
    private String unique() { return "u_" + UUID.randomUUID().toString().replace("-", ""); }
    private String bearer(String access) { return "Bearer " + access; }
    private JsonNode send(MockHttpServletRequestBuilder request, Object body, int expectedStatus) throws Exception {
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body));
        var response = mvc.perform(request).andReturn().getResponse();
        // Avoid MockMvc's automatic failed-result dump, which includes passwords and tokens.
        assertThat(response.getStatus()).as("HTTP status for %s", request.buildRequest(new org.springframework.mock.web.MockServletContext()).getRequestURI())
                .isEqualTo(expectedStatus);
        return json.readTree(response.getContentAsByteArray());
    }
}
