package com.savyint.ob.tpp;

import com.savyint.ob.tpp.common.ApiException;
import com.savyint.ob.tpp.role.Role;
import com.savyint.ob.tpp.role.RoleRepository;
import com.savyint.ob.tpp.role.RoleService;
import com.savyint.ob.tpp.security.CmsPrincipal;
import com.savyint.ob.tpp.user.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock UserRepository users;
    @Mock RoleRepository roles;
    @Mock RoleService roleService;
    @Mock PasswordEncoder passwords;
    @Mock UserMapper mapper;
    @InjectMocks UserService service;
    private User target;
    private CmsPrincipal actor;

    @BeforeEach
    void setup() {
        Role admin = new Role();
        admin.setCode("ADMIN");
        ReflectionTestUtils.setField(admin, "id", "admin-role");
        target = new User();
        ReflectionTestUtils.setField(target, "id", "target");
        target.setRoles(new HashSet<>(Set.of(admin)));
        actor = new CmsPrincipal("actor", "administrator", "session", Set.of("ADMIN"), Set.of("USER_ROLE_ASSIGN"));
        when(users.lockById("target")).thenReturn(Optional.of(target));
    }

    @Test
    void deletingLastActiveAdminIsRejectedBeforeMutation() {
        when(users.countActiveAdmins()).thenReturn(1L);
        assertThatThrownBy(() -> service.delete("target", actor)).isInstanceOf(ApiException.class)
                .hasMessageContaining("last active administrator");
        assertThat(target.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(target.getPasswordVersion()).isZero();
        verify(roles).lockAdministration();
    }

    @Test
    void deletingOneOfSeveralAdminsIsAllowedAndInvalidatesSessions() {
        when(users.countActiveAdmins()).thenReturn(2L);
        service.delete("target", actor);
        assertThat(target.getStatus()).isEqualTo(UserStatus.DELETED);
        assertThat(target.getPasswordVersion()).isEqualTo(1);
    }

    @Test
    void lockingLastAdminIsRejectedBeforeMutation() {
        when(users.countActiveAdmins()).thenReturn(1L);
        var request = new UserDtos.Update("admin@example.test", "Admin", null, null, UserStatus.LOCKED);
        assertThatThrownBy(() -> service.update("target", request, actor)).isInstanceOf(ApiException.class)
                .hasMessageContaining("last active administrator");
        assertThat(target.getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void removingLastAdminsRoleIsRejected() {
        when(users.countActiveAdmins()).thenReturn(1L);
        when(roleService.resolve(anySet(), eq(actor))).thenReturn(Set.of());
        assertThatThrownBy(() -> service.assignRoles("target", new UserDtos.AssignRoles(Set.of()), actor))
                .isInstanceOf(ApiException.class).hasMessageContaining("last active administrator");
        assertThat(target.getRoles()).extracting(Role::getCode).containsExactly("ADMIN");
    }

    @Test
    void nonAdminCannotModifyAnAdminAccount() {
        var manager = new CmsPrincipal("manager", "manager", "session", Set.of("MANAGER"), Set.of("USER_DELETE"));
        assertThatThrownBy(() -> service.delete("target", manager)).isInstanceOf(ApiException.class)
                .hasMessageContaining("Only administrators");
        verify(users, never()).countActiveAdmins();
    }
}
