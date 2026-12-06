package com.savyint.ob.tpp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.savyint.ob.tpp.config.AdminBootstrap;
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
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Testcontainers
class DefaultAdminIntegrationTest {
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("cms_default_test").withUsername("cms_test")
            .withPassword(UUID.randomUUID().toString());

    @DynamicPropertySource
    static void configuration(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("cms.security.jwt-secret", () -> UUID.randomUUID() + "-" + UUID.randomUUID());
        registry.add("cms.bootstrap.username", () -> "");
        registry.add("cms.bootstrap.email", () -> "");
        registry.add("cms.bootstrap.password", () -> "");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired AdminBootstrap bootstrap;

    @Test
    void defaultAdminCanManageUsersAndPasswordChangeSurvivesBootstrap() throws Exception {
        var login = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("username", "admin", "password", "Admin@123"))))
                .andExpect(status().isOk()).andReturn();
        var data = json.readTree(login.getResponse().getContentAsByteArray()).get("data");
        String authorization = "Bearer " + data.get("accessToken").asText();
        assertThat(data.get("user").get("roles").toString()).contains("ADMIN");
        mvc.perform(get("/api/v1/users").header("Authorization", authorization)).andExpect(status().isOk());
        String changedPassword = UUID.randomUUID().toString();
        mvc.perform(put("/api/v1/account/me/password").header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(
                                Map.of("currentPassword", "Admin@123", "newPassword", changedPassword))))
                .andExpect(status().isOk());
        String changedHash = users.findByUsername("admin").orElseThrow().getPasswordHash();
        bootstrap.run(null);
        assertThat(users.findByUsername("admin").orElseThrow().getPasswordHash()).isEqualTo(changedHash);
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("username", "admin", "password", changedPassword))))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(Map.of("username", "admin", "password", "Admin@123"))))
                .andExpect(status().isUnauthorized());
    }
}
