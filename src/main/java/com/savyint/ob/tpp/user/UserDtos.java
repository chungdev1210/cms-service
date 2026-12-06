package com.savyint.ob.tpp.user;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.Set;

public final class UserDtos {
    private UserDtos() { }

    public record Register(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_.-]{3,50}") String username,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 10, max = 72) String password,
            @NotBlank @Size(max = 100) String fullName) { }

    public record Create(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_.-]{3,50}") String username,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 10, max = 72) String password,
            @NotBlank @Size(max = 100) String fullName,
            @NotNull @Size(max = 30) Set<@NotBlank String> roleIds) { }

    public record ProfileUpdate(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 100) String fullName,
            @Size(max = 30) String phone,
            @Size(max = 500) String address) { }

    public record Update(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 100) String fullName,
            @Size(max = 30) String phone,
            @Size(max = 500) String address,
            @NotNull UserStatus status) { }

    public record AssignRoles(@NotNull @Size(max = 30) Set<@NotBlank String> roleIds) { }

    public record ChangePassword(@NotBlank @Size(max = 72) String currentPassword,
            @NotBlank @Size(min = 10, max = 72) String newPassword) { }

    public record View(String id, String username, String email, String fullName, String phone,
                       String address, UserStatus status, Set<String> roleIds, Set<String> roles,
                       Set<String> permissions, Instant createdAt, Instant updatedAt) { }
}
