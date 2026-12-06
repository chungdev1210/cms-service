package com.savyint.ob.tpp.auth;

import com.savyint.ob.tpp.common.ApiException;
import com.savyint.ob.tpp.security.CmsPrincipal;
import com.savyint.ob.tpp.security.JwtService;
import com.savyint.ob.tpp.security.SecurityProperties;
import com.savyint.ob.tpp.user.User;
import com.savyint.ob.tpp.user.UserMapper;
import com.savyint.ob.tpp.user.UserRepository;
import com.savyint.ob.tpp.user.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final AuthSessionRepository sessions;
    private final PasswordEncoder passwords;
    private final JwtService jwt;
    private final SecurityProperties properties;
    private final UserMapper mapper;
    private static final SecureRandom RANDOM = new SecureRandom();

    // Authentication failures must commit the failed-password counter.
    @Transactional(noRollbackFor = ApiException.class)
    public AuthDtos.Tokens login(AuthDtos.Login request) {
        User user = users.lockByUsername(request.username().trim().toLowerCase(Locale.ROOT))
                .orElseThrow(ApiException::unauthorized);
        Instant now = Instant.now();
        if (user.getStatus() != UserStatus.ACTIVE
                || user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw ApiException.unauthorized();
        }
        if (user.getLockedUntil() != null) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
        }
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72
                || !passwords.matches(request.password(), user.getPasswordHash())) {
            int failures = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(failures);
            if (failures >= 5) user.setLockedUntil(now.plus(15, ChronoUnit.MINUTES));
            throw ApiException.unauthorized();
        }
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        String refresh = randomToken();
        AuthSession session = new AuthSession();
        session.setUser(user);
        session.setRefreshHash(hash(refresh));
        session.setExpiresAt(now.plus(properties.refreshTtl()));
        session.setPasswordVersion(user.getPasswordVersion());
        sessions.saveAndFlush(session);
        return tokens(session, refresh);
    }

    @Transactional
    public AuthDtos.Tokens refresh(String refreshToken) {
        var session = sessions.lockByRefreshHash(hash(refreshToken)).orElseThrow(ApiException::unauthorized);
        User user = session.getUser();
        if (session.isRevoked() || !session.getExpiresAt().isAfter(Instant.now())
                || user.getStatus() != UserStatus.ACTIVE
                || session.getPasswordVersion() != user.getPasswordVersion()) throw ApiException.unauthorized();
        String replacement = randomToken();
        session.setRefreshHash(hash(replacement));
        sessions.flush();
        return tokens(session, replacement);
    }

    @Transactional
    public void logout(CmsPrincipal principal) {
        var session = sessions.findById(principal.sessionId()).orElseThrow(ApiException::unauthorized);
        if (!session.getUser().getId().equals(principal.userId())) throw ApiException.unauthorized();
        session.setRevoked(true);
    }

    private AuthDtos.Tokens tokens(AuthSession session, String refresh) {
        return new AuthDtos.Tokens(jwt.createAccessToken(session), refresh, "Bearer",
                properties.accessTtl().toSeconds(), mapper.toView(session.getUser()));
    }

    private static String randomToken() {
        byte[] bytes = new byte[48];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
