package com.savyint.ob.tpp.user;

import com.savyint.ob.tpp.common.ApiResponse;
import com.savyint.ob.tpp.common.PageResponse;
import com.savyint.ob.tpp.security.CmsPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService users;

    @GetMapping
    @PreAuthorize("hasAuthority('USER_VIEW')")
    @Operation(summary = "Search users with pagination, filters and whitelisted sorting")
    public ApiResponse<PageResponse<UserDtos.View>> list(
            @RequestParam(required = false) @Size(max = 100) String keyword,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {
        return ApiResponse.ok(users.list(keyword, status, page, size, sort, direction));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_VIEW')")
    @Operation(summary = "Get a user by id")
    public ApiResponse<UserDtos.View> get(@PathVariable String id) { return ApiResponse.ok(users.get(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('USER_CREATE')")
    @Operation(summary = "Create a user; nonempty roles also require USER_ROLE_ASSIGN")
    public ApiResponse<UserDtos.View> create(@Valid @RequestBody UserDtos.Create request,
                                            @AuthenticationPrincipal CmsPrincipal actor) {
        return ApiResponse.ok(users.create(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_UPDATE')")
    @Operation(summary = "Update a user profile and ACTIVE or LOCKED status")
    public ApiResponse<UserDtos.View> update(@PathVariable String id, @Valid @RequestBody UserDtos.Update request,
                                            @AuthenticationPrincipal CmsPrincipal actor) {
        return ApiResponse.ok(users.update(id, request, actor));
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('USER_ROLE_ASSIGN')")
    @Operation(summary = "Replace the complete set of roles assigned to a user")
    public ApiResponse<UserDtos.View> assignRoles(@PathVariable String id,
            @Valid @RequestBody UserDtos.AssignRoles request, @AuthenticationPrincipal CmsPrincipal actor) {
        return ApiResponse.ok(users.assignRoles(id, request, actor));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_DELETE')")
    @Operation(summary = "Soft-delete a user and invalidate all login sessions")
    public ApiResponse<Void> delete(@PathVariable String id, @AuthenticationPrincipal CmsPrincipal actor) {
        users.delete(id, actor);
        return ApiResponse.ok(null);
    }
}
