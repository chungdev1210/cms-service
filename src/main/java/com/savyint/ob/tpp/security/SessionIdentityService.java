package com.savyint.ob.tpp.security;

import com.savyint.ob.tpp.auth.AuthSessionRepository;
import com.savyint.ob.tpp.common.ApiException;
import com.savyint.ob.tpp.role.Role;
import com.savyint.ob.tpp.user.UserStatus;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SessionIdentityService {
    private final AuthSessionRepository sessions;

    @Transactional(readOnly = true)
    public CmsPrincipal resolve(Claims claims) {
        String sessionId = claims.get("sid", String.class);
        if (sessionId == null || claims.getSubject() == null) throw ApiException.unauthorized();
        var session = sessions.findById(sessionId).orElseThrow(ApiException::unauthorized);
        var user = session.getUser();
        Long passwordVersion = claims.get("pv", Long.class);
        if (session.isRevoked() || !session.getExpiresAt().isAfter(Instant.now())
                || user.getStatus() != UserStatus.ACTIVE || !user.getId().equals(claims.getSubject())
                || passwordVersion == null || passwordVersion != user.getPasswordVersion()
                || session.getPasswordVersion() != user.getPasswordVersion()) {
            throw ApiException.unauthorized();
        }
        return new CmsPrincipal(user.getId(), user.getUsername(), sessionId,
                user.getRoles().stream().map(Role::getCode).collect(Collectors.toUnmodifiableSet()),
                user.getRoles().stream().flatMap(r -> r.getPermissions().stream())
                        .map(Enum::name).collect(Collectors.toUnmodifiableSet()));
    }
}
