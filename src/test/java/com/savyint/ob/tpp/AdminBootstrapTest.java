package com.savyint.ob.tpp;

import com.savyint.ob.tpp.config.AdminBootstrap;
import com.savyint.ob.tpp.config.BootstrapProperties;
import com.savyint.ob.tpp.role.Role;
import com.savyint.ob.tpp.role.RoleRepository;
import com.savyint.ob.tpp.user.*;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapTest {
    @Mock UserService userService;
    @Mock UserRepository users;
    @Mock RoleRepository roles;
    private Role admin;

    @BeforeEach
    void setup() {
        admin = new Role();
        admin.setCode("ADMIN");
    }

    private void run(BootstrapProperties properties) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            new AdminBootstrap(properties, userService, users, roles, factory.getValidator()).run(null);
        }
    }

    @Test
    void blankSettingsCreateActiveDefaultAdminWithBcryptHash() {
        when(roles.findByCode("ADMIN")).thenReturn(Optional.of(admin));
        run(new BootstrapProperties("", "", ""));
        var captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(captor.capture());
        User created = captor.getValue();
        assertThat(created.getUsername()).isEqualTo("admin");
        assertThat(created.getEmail()).isEqualTo("admin@example.test");
        assertThat(created.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(created.getRoles()).containsExactly(admin);
        assertThat(new BCryptPasswordEncoder().matches("Admin@123", created.getPasswordHash())).isTrue();
        verify(roles).lockAdministration();
        verifyNoInteractions(userService);
    }

    @Test
    void existingActiveAdminPreventsCreatingOrResettingDefault() {
        when(users.countActiveAdmins()).thenReturn(1L);
        run(new BootstrapProperties(null, null, null));
        verify(users, never()).saveAndFlush(any());
        verify(users, never()).existsByUsername(any());
        verifyNoInteractions(userService);
    }

    @Test
    void reservedDefaultUsernameIsNeverElevatedOrUnlocked() {
        when(users.existsByUsername("admin")).thenReturn(true);
        assertThatThrownBy(() -> run(new BootstrapProperties("", "", "")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("identity is already in use");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void reservedDefaultEmailIsRejected() {
        when(users.existsByEmail("admin@example.test")).thenReturn(true);
        assertThatThrownBy(() -> run(new BootstrapProperties("", "", "")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("identity is already in use");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void partialCustomSettingsFailInsteadOfFallingBackToDefault() {
        assertThatThrownBy(() -> run(new BootstrapProperties("custom", "", "")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("together");
        verifyNoInteractions(users, roles, userService);
    }

    @Test
    void customExistingAdminPasswordIsNeverReset() {
        User existing = new User();
        existing.setRoles(Set.of(admin));
        existing.setPasswordHash("existing-hash");
        when(users.findByUsername("custom")).thenReturn(Optional.of(existing));
        run(new BootstrapProperties("custom", "custom@example.test", "custom-password"));
        assertThat(existing.getPasswordHash()).isEqualTo("existing-hash");
        verifyNoInteractions(userService);
        verify(users, never()).saveAndFlush(any());
    }
}
