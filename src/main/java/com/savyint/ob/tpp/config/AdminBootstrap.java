package com.savyint.ob.tpp.config;

import com.savyint.ob.tpp.role.RoleRepository;
import com.savyint.ob.tpp.user.*;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {
    // Public local-learning default, stored only as a BCrypt hash (cost 12).
    private static final String DEFAULT_PASSWORD_HASH = "$2a$12$wPSZWpTF8eLjO8r5Xz.n3.4oCOVqViDLmo.RTY1aheu.8Y0H9AtOa";
    private final BootstrapProperties properties;
    private final UserService userService;
    private final UserRepository users;
    private final RoleRepository roles;
    private final Validator validator;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean configured = hasText(properties.username()) || hasText(properties.email()) || hasText(properties.password());
        if (!configured) {
            createDefaultAdmin();
            return;
        }
        var request = new UserDtos.Register(properties.username(), properties.email(), properties.password(), "CMS Administrator");
        if (!validator.validate(request).isEmpty()) {
            throw new IllegalStateException("Supply valid CMS_ADMIN_USERNAME, CMS_ADMIN_EMAIL and CMS_ADMIN_PASSWORD together");
        }
        roles.lockAdministration();
        var existing = users.findByUsername(properties.username().toLowerCase(java.util.Locale.ROOT));
        if (existing.isPresent()) {
            User user = existing.get();
            if (user.getStatus() != UserStatus.ACTIVE || user.getRoles().stream().noneMatch(r -> r.getCode().equals("ADMIN"))) {
                throw new IllegalStateException("Bootstrap username already belongs to a non-active or non-admin account");
            }
            return; // Never reset an existing administrator's password on startup.
        }
        if (users.countActiveAdmins() > 0) {
            throw new IllegalStateException("An administrator already exists; create additional users through the API");
        }
        var view = userService.register(request);
        User created = users.findById(view.id()).orElseThrow();
        created.getRoles().clear();
        created.getRoles().add(roles.findByCode("ADMIN").orElseThrow());
    }

    private void createDefaultAdmin() {
        roles.lockAdministration();
        if (users.countActiveAdmins() > 0) return;
        if (users.existsByUsername("admin") || users.existsByEmail("admin@example.test")) {
            throw new IllegalStateException("Default administrator identity is already in use; configure CMS_ADMIN settings explicitly");
        }
        User user = new User();
        user.setUsername("admin");
        user.setEmail("admin@example.test");
        user.setFullName("CMS Administrator");
        user.setPasswordHash(DEFAULT_PASSWORD_HASH);
        user.getRoles().add(roles.findByCode("ADMIN").orElseThrow());
        users.saveAndFlush(user);
    }

    private boolean hasText(String value) { return value != null && !value.isBlank(); }
}
