package com.savyint.ob.tpp.auth;

import com.savyint.ob.tpp.user.UserDtos;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() { }
    public record Login(@NotBlank @Size(max = 50) String username,
                        @NotBlank @Size(max = 72) String password) { }
    public record Refresh(@NotBlank @Size(max = 200) String refreshToken) { }
    public record Tokens(String accessToken, String refreshToken, String tokenType,
                         long expiresIn, UserDtos.View user) { }
}
