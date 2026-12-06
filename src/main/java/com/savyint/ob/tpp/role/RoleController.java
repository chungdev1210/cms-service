package com.savyint.ob.tpp.role;

import com.savyint.ob.tpp.common.ApiResponse;
import com.savyint.ob.tpp.common.PageResponse;
import com.savyint.ob.tpp.security.CmsPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/roles")
@RequiredArgsConstructor
public class RoleController {
    private final RoleService roles;

    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_VIEW')")
    @Operation(summary = "List roles with pagination")
    public ApiResponse<PageResponse<RoleDtos.View>> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.ok(roles.list(page, size));
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAuthority('ROLE_VIEW')")
    @Operation(summary = "List supported permission codes for the role editor")
    public ApiResponse<List<Permission>> permissions() { return ApiResponse.ok(List.of(Permission.values())); }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_VIEW')")
    @Operation(summary = "Get a role and its permissions")
    public ApiResponse<RoleDtos.View> get(@PathVariable String id) { return ApiResponse.ok(roles.get(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ROLE_CREATE')")
    @Operation(summary = "Create a custom role")
    public ApiResponse<RoleDtos.View> create(@Valid @RequestBody RoleDtos.Write request,
                                            @AuthenticationPrincipal CmsPrincipal actor) {
        return ApiResponse.ok(roles.create(request, actor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_UPDATE')")
    @Operation(summary = "Update a custom role and replace its permissions")
    public ApiResponse<RoleDtos.View> update(@PathVariable String id, @Valid @RequestBody RoleDtos.Write request,
                                            @AuthenticationPrincipal CmsPrincipal actor) {
        return ApiResponse.ok(roles.update(id, request, actor));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_DELETE')")
    @Operation(summary = "Delete an unassigned custom role")
    public ApiResponse<Void> delete(@PathVariable String id, @AuthenticationPrincipal CmsPrincipal actor) {
        roles.delete(id, actor);
        return ApiResponse.ok(null);
    }
}
