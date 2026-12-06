package com.savyint.ob.tpp.user;

import com.savyint.ob.tpp.common.ApiResponse;
import com.savyint.ob.tpp.security.CmsPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/account")
@RequiredArgsConstructor
public class AccountController {
    private final UserService users;

    @GetMapping("/me")
    @Operation(summary = "Get your profile, roles and effective permissions")
    public ApiResponse<UserDtos.View> me(@AuthenticationPrincipal CmsPrincipal actor) {
        return ApiResponse.ok(users.get(actor.userId()));
    }

    @PutMapping("/me")
    @Operation(summary = "Update your profile without changing roles or account status")
    public ApiResponse<UserDtos.View> update(@AuthenticationPrincipal CmsPrincipal actor,
                                           @Valid @RequestBody UserDtos.ProfileUpdate request) {
        return ApiResponse.ok(users.updateProfile(actor, request));
    }

    @PutMapping("/me/password")
    @Operation(summary = "Change your password and invalidate all existing login sessions")
    public ApiResponse<Void> password(@AuthenticationPrincipal CmsPrincipal actor,
                                     @Valid @RequestBody UserDtos.ChangePassword request) {
        users.changePassword(actor, request);
        return ApiResponse.ok(null);
    }
}
