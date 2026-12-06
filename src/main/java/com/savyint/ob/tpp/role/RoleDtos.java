package com.savyint.ob.tpp.role;

import jakarta.validation.constraints.*;
import java.util.Set;

public final class RoleDtos {
    private RoleDtos() { }
    public record Write(
            @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,49}") String code,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 500) String description,
            @NotNull Set<@NotNull Permission> permissions) { }
    public record View(String id, String code, String name, String description,
                       boolean systemRole, Set<Permission> permissions) {
        public static View from(Role role) {
            return new View(role.getId(), role.getCode(), role.getName(), role.getDescription(),
                    role.isSystemRole(), Set.copyOf(role.getPermissions()));
        }
    }
}
