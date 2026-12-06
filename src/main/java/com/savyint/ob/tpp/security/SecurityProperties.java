package com.savyint.ob.tpp.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import java.time.Duration;
import java.util.List;

@Validated
@ConfigurationProperties("cms.security")
public record SecurityProperties(@NotBlank String jwtSecret, @NotBlank String issuer,
        @NotNull Duration accessTtl, @NotNull Duration refreshTtl,
        @NotEmpty List<String> allowedOrigins) { }
