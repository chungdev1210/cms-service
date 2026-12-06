package com.savyint.ob.tpp.auth;

import com.savyint.ob.tpp.common.ApiResponse;
import com.savyint.ob.tpp.security.CmsPrincipal;
import com.savyint.ob.tpp.user.UserDtos;
import com.savyint.ob.tpp.user.UserService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;
    private final UserService users;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a CMS member account", security = {})
    public ApiResponse<UserDtos.View> register(@Valid @RequestBody UserDtos.Register request) {
        return ApiResponse.ok(users.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Log in with a local username and password", security = {})
    public ApiResponse<AuthDtos.Tokens> login(@Valid @RequestBody AuthDtos.Login request) {
        return ApiResponse.ok(auth.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate a refresh token and issue an access token", security = {})
    public ApiResponse<AuthDtos.Tokens> refresh(@Valid @RequestBody AuthDtos.Refresh request) {
        return ApiResponse.ok(auth.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the current login session")
    public ApiResponse<Void> logout(@AuthenticationPrincipal CmsPrincipal actor) {
        auth.logout(actor);
        return ApiResponse.ok(null);
    }
}
