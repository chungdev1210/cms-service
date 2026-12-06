package com.savyint.ob.tpp.user;

import com.savyint.ob.tpp.common.BaseEntity;
import com.savyint.ob.tpp.role.Role;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@Entity
@Table(name = "cms_users")
public class User extends BaseEntity {
    @Column(nullable = false, unique = true, length = 50)
    private String username;
    @Column(nullable = false, unique = true, length = 254)
    private String email;
    @Column(nullable = false, length = 100)
    private String fullName;
    @Column(length = 30)
    private String phone;
    @Column(length = 500)
    private String address;
    @Column(nullable = false, length = 100)
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;
    @Column(nullable = false)
    private long passwordVersion;
    @Column(nullable = false)
    private int failedLoginAttempts;
    private Instant lockedUntil;
    @ManyToMany
    @JoinTable(name = "cms_user_roles", joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();
}
