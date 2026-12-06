package com.savyint.ob.tpp.role;

import com.savyint.ob.tpp.common.ApiException;
import com.savyint.ob.tpp.common.PageResponse;
import com.savyint.ob.tpp.security.CmsPrincipal;
import com.savyint.ob.tpp.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoleService {
    private final RoleRepository roles;
    private final UserRepository users;

    public PageResponse<RoleDtos.View> list(int page, int size) {
        return PageResponse.from(roles.findAll(PageRequest.of(page, size, Sort.by("code")))
                .map(RoleDtos.View::from));
    }

    public RoleDtos.View get(String id) { return RoleDtos.View.from(required(id)); }

    @Transactional
    public RoleDtos.View create(RoleDtos.Write request, CmsPrincipal actor) {
        roles.lockAdministration();
        checkGrant(request.permissions(), actor);
        if (roles.existsByCode(request.code())) throw ApiException.conflict("Role code already exists");
        Role role = new Role();
        apply(role, request);
        return RoleDtos.View.from(roles.saveAndFlush(role));
    }

    @Transactional
    public RoleDtos.View update(String id, RoleDtos.Write request, CmsPrincipal actor) {
        roles.lockAdministration();
        Role role = required(id);
        if (role.isSystemRole()) throw ApiException.conflict("System roles cannot be modified");
        checkGrant(role.getPermissions(), actor);
        checkGrant(request.permissions(), actor);
        if (!role.getCode().equals(request.code()) && roles.existsByCode(request.code())) {
            throw ApiException.conflict("Role code already exists");
        }
        apply(role, request);
        roles.flush();
        return RoleDtos.View.from(role);
    }

    @Transactional
    public void delete(String id, CmsPrincipal actor) {
        roles.lockAdministration();
        Role role = required(id);
        if (role.isSystemRole()) throw ApiException.conflict("System roles cannot be deleted");
        checkGrant(role.getPermissions(), actor);
        if (users.existsByRoles_Id(id)) throw ApiException.conflict("Role is still assigned to users");
        roles.delete(role);
    }

    public Set<Role> resolve(Set<String> ids, CmsPrincipal actor) {
        Set<Role> selected = new HashSet<>(roles.findAllById(ids));
        if (selected.size() != ids.size()) throw ApiException.notFound("Role");
        for (Role role : selected) {
            if (role.getCode().equals("ADMIN") && !actor.isAdmin()) {
                throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only administrators can assign ADMIN");
            }
            checkGrant(role.getPermissions(), actor);
        }
        return selected;
    }

    private Role required(String id) {
        return roles.findById(id).orElseThrow(() -> ApiException.notFound("Role"));
    }

    private void apply(Role role, RoleDtos.Write request) {
        role.setCode(request.code());
        role.setName(request.name().trim());
        role.setDescription(request.description());
        role.setPermissions(new HashSet<>(request.permissions()));
    }

    private void checkGrant(Set<Permission> permissions, CmsPrincipal actor) {
        if (!actor.isAdmin() && permissions.stream().anyMatch(p -> !actor.permissions().contains(p.name()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Cannot manage permissions beyond your own");
        }
    }
}
