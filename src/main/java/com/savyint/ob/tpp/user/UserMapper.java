package com.savyint.ob.tpp.user;

import com.savyint.ob.tpp.role.Role;
import org.springframework.stereotype.Component;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Component
public class UserMapper {
    public UserDtos.View toView(User user) {
        return new UserDtos.View(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(),
                user.getPhone(), user.getAddress(), user.getStatus(),
                user.getRoles().stream().map(Role::getId).collect(Collectors.toCollection(TreeSet::new)),
                user.getRoles().stream().map(Role::getCode).collect(Collectors.toCollection(TreeSet::new)),
                user.getRoles().stream().flatMap(r -> r.getPermissions().stream()).map(Enum::name)
                        .collect(Collectors.toCollection(TreeSet::new)), user.getCreatedAt(), user.getUpdatedAt());
    }
}
