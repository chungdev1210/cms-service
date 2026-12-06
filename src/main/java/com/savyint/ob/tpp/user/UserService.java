package com.savyint.ob.tpp.user;

import com.savyint.ob.tpp.common.ApiException;
import com.savyint.ob.tpp.common.PageResponse;
import com.savyint.ob.tpp.role.Role;
import com.savyint.ob.tpp.role.RoleRepository;
import com.savyint.ob.tpp.role.RoleService;
import com.savyint.ob.tpp.security.CmsPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "username", "email", "fullName", "status");
    private final UserRepository users;
    private final RoleRepository roles;
    private final RoleService roleService;
    private final PasswordEncoder passwords;
    private final UserMapper mapper;

    @Transactional
    public UserDtos.View register(UserDtos.Register request) {
        User user = newUser(request.username(), request.email(), request.password(), request.fullName());
        user.getRoles().add(roles.findByCode("MEMBER").orElseThrow(() -> new IllegalStateException("Missing MEMBER role")));
        return mapper.toView(users.saveAndFlush(user));
    }

    @Transactional
    public UserDtos.View create(UserDtos.Create request, CmsPrincipal actor) {
        roles.lockAdministration();
        User user = newUser(request.username(), request.email(), request.password(), request.fullName());
        if (!request.roleIds().isEmpty() && !actor.permissions().contains("USER_ROLE_ASSIGN")) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Assigning roles requires USER_ROLE_ASSIGN");
        }
        user.setRoles(roleService.resolve(request.roleIds(), actor));
        return mapper.toView(users.saveAndFlush(user));
    }

    public PageResponse<UserDtos.View> list(String keyword, UserStatus status, int page, int size,
                                          String sort, Sort.Direction direction) {
        if (!SORT_FIELDS.contains(sort)) throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT", "Unsupported sort field");
        Specification<User> specification = (root, query, cb) -> cb.notEqual(root.get("status"), UserStatus.DELETED);
        if (status != null) specification = specification.and((root, query, cb) -> cb.equal(root.get("status"), status));
        if (keyword != null && !keyword.isBlank()) {
            String value = "%" + keyword.trim().toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            specification = specification.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("username")), value, '\\'),
                    cb.like(cb.lower(root.get("email")), value, '\\'),
                    cb.like(cb.lower(root.get("fullName")), value, '\\')));
        }
        return PageResponse.from(users.findAll(specification, PageRequest.of(page, size,
                Sort.by(direction, sort).and(Sort.by("id")))).map(mapper::toView));
    }

    public UserDtos.View get(String id) { return mapper.toView(required(id)); }

    @Transactional
    public UserDtos.View update(String id, UserDtos.Update request, CmsPrincipal actor) {
        roles.lockAdministration();
        User user = locked(id);
        protectAdmin(user, actor);
        if (request.status() == UserStatus.DELETED) throw ApiException.conflict("Use the delete endpoint");
        if (user.getStatus() != request.status()) {
            if (id.equals(actor.userId())) throw ApiException.conflict("Cannot change your own account status");
            protectLastAdmin(user, request.status() == UserStatus.ACTIVE, user.getRoles());
            user.setStatus(request.status());
            user.setPasswordVersion(user.getPasswordVersion() + 1);
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
        }
        profile(user, request.email(), request.fullName(), request.phone(), request.address());
        users.flush();
        return mapper.toView(user);
    }

    @Transactional
    public UserDtos.View updateProfile(CmsPrincipal actor, UserDtos.ProfileUpdate request) {
        User user = locked(actor.userId());
        profile(user, request.email(), request.fullName(), request.phone(), request.address());
        users.flush();
        return mapper.toView(user);
    }

    @Transactional
    public void changePassword(CmsPrincipal actor, UserDtos.ChangePassword request) {
        User user = locked(actor.userId());
        validatePassword(request.newPassword());
        if (request.currentPassword().getBytes(StandardCharsets.UTF_8).length > 72
                || !passwords.matches(request.currentPassword(), user.getPasswordHash())) throw ApiException.unauthorized();
        if (passwords.matches(request.newPassword(), user.getPasswordHash())) {
            throw ApiException.conflict("New password must differ from the current password");
        }
        user.setPasswordHash(passwords.encode(request.newPassword()));
        user.setPasswordVersion(user.getPasswordVersion() + 1);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
    }

    @Transactional
    public UserDtos.View assignRoles(String id, UserDtos.AssignRoles request, CmsPrincipal actor) {
        roles.lockAdministration();
        User user = locked(id);
        protectAdmin(user, actor);
        if (id.equals(actor.userId())) throw ApiException.conflict("Cannot replace your own roles");
        roleService.resolve(user.getRoles().stream().map(Role::getId)
                .collect(java.util.stream.Collectors.toSet()), actor);
        Set<Role> selected = roleService.resolve(request.roleIds(), actor);
        protectLastAdmin(user, user.getStatus() == UserStatus.ACTIVE, selected);
        user.setRoles(selected);
        users.flush();
        return mapper.toView(user);
    }

    @Transactional
    public void delete(String id, CmsPrincipal actor) {
        roles.lockAdministration();
        User user = locked(id);
        protectAdmin(user, actor);
        if (id.equals(actor.userId())) throw ApiException.conflict("Cannot delete your own account");
        protectLastAdmin(user, false, user.getRoles());
        user.setStatus(UserStatus.DELETED);
        user.setPasswordVersion(user.getPasswordVersion() + 1);
    }

    private User newUser(String username, String email, String password, String fullName) {
        validatePassword(password);
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsername(normalizedUsername) || users.existsByEmail(normalizedEmail)) {
            throw ApiException.conflict("Username or email already exists");
        }
        User user = new User();
        user.setUsername(normalizedUsername);
        user.setEmail(normalizedEmail);
        user.setFullName(fullName.trim());
        user.setPasswordHash(passwords.encode(password));
        return user;
    }

    private void profile(User user, String email, String fullName, String phone, String address) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailAndIdNot(normalizedEmail, user.getId())) throw ApiException.conflict("Email already exists");
        user.setEmail(normalizedEmail);
        user.setFullName(fullName.trim());
        user.setPhone(phone == null ? null : phone.trim());
        user.setAddress(address == null ? null : address.trim());
    }

    private User required(String id) {
        return users.findById(id).filter(u -> u.getStatus() != UserStatus.DELETED)
                .orElseThrow(() -> ApiException.notFound("User"));
    }

    private User locked(String id) {
        return users.lockById(id).filter(u -> u.getStatus() != UserStatus.DELETED)
                .orElseThrow(() -> ApiException.notFound("User"));
    }

    private void protectAdmin(User user, CmsPrincipal actor) {
        if (isAdmin(user.getRoles()) && !actor.isAdmin()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only administrators can manage ADMIN accounts");
        }
    }

    private void protectLastAdmin(User user, boolean activeAfter, Set<Role> rolesAfter) {
        if (user.getStatus() == UserStatus.ACTIVE && isAdmin(user.getRoles())
                && (!activeAfter || !isAdmin(rolesAfter)) && users.countActiveAdmins() <= 1) {
            throw ApiException.conflict("Cannot remove the last active administrator");
        }
    }

    private boolean isAdmin(Set<Role> userRoles) {
        return userRoles.stream().anyMatch(role -> role.getCode().equals("ADMIN"));
    }

    private void validatePassword(String password) {
        if (password == null || password.isBlank() || password.length() < 10
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD", "Password must have at least 10 characters and at most 72 UTF-8 bytes");
        }
    }
}
