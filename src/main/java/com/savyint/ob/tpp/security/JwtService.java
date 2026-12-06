package com.savyint.ob.tpp.security;

import com.savyint.ob.tpp.auth.AuthSession;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {
    private final SecurityProperties properties;
    private final SecretKey key;

    public JwtService(SecurityProperties properties) {
        this.properties = properties;
        byte[] bytes = properties.jwtSecret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32 || properties.accessTtl().isNegative() || properties.accessTtl().isZero()
                || properties.refreshTtl().compareTo(properties.accessTtl()) <= 0) {
            throw new IllegalArgumentException("Configure a JWT key of at least 32 bytes and positive token TTLs");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public String createAccessToken(AuthSession session) {
        Instant now = Instant.now();
        return Jwts.builder().issuer(properties.issuer()).subject(session.getUser().getId())
                .id(UUID.randomUUID().toString()).issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.accessTtl())))
                .claim("type", "ACCESS").claim("sid", session.getId())
                .claim("pv", session.getPasswordVersion()).signWith(key).compact();
    }

    public Claims parseAccessToken(String token) {
        return Jwts.parser().verifyWith(key).requireIssuer(properties.issuer())
                .require("type", "ACCESS").build().parseSignedClaims(token).getPayload();
    }
}
