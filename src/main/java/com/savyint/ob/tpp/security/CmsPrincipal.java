package com.savyint.ob.tpp.security;

import java.util.Set;

public record CmsPrincipal(String userId, String username, String sessionId,
                           Set<String> roles, Set<String> permissions) {
    public boolean isAdmin() { return roles.contains("ADMIN"); }
}
