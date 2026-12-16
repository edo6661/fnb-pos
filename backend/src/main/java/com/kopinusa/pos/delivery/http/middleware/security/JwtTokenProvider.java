package com.kopinusa.pos.delivery.http.middleware.security;

import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtTokenProvider {

    private final SecretKey secretKey;
    private final long expirationHours;

    public JwtTokenProvider(
            @Value("${app.security.jwt-secret}") String jwtSecret,
            @Value("${app.security.jwt-expiration-hours:24}") long expirationHours
    ) {
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("JWT secret must be at least 32 bytes");
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationHours = expirationHours;
    }

    public String generateToken(User user) {
        Instant now = Instant.now();
        Instant expiry = now.plus(expirationHours, ChronoUnit.HOURS);

        var builder = Jwts.builder()
                .subject(user.username())
                .claim("user_id", user.id().toString())
                .claim("role", user.role().name())
                .claim("full_name", user.fullName())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry));

        if (user.branchId() != null) {
            builder.claim("assigned_branch_id", user.branchId().toString());
        }

        return builder.signWith(secretKey).compact();
    }

    public AuthenticatedUser parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            UUID userId = UUID.fromString(claims.get("user_id", String.class));
            String username = claims.getSubject();
            String fullName = claims.get("full_name", String.class);
            UserRole role = UserRole.valueOf(claims.get("role", String.class));
            String rawBranchId = claims.get("assigned_branch_id", String.class);
            UUID assignedBranchId = rawBranchId != null && !rawBranchId.isBlank()
                    ? UUID.fromString(rawBranchId)
                    : null;

            return new AuthenticatedUser(userId, username, fullName, role, assignedBranchId);
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }
}
