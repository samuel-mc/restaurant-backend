package com.platolisto.restaurant_backend.security;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** {@link RevokedTokenStore} sobre Postgres (tabla {@code revoked_jwt_tokens}, V1003). */
@Component
@RequiredArgsConstructor
public class JdbcRevokedTokenStore implements RevokedTokenStore {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void save(String jti, Instant expiresAt) {
        jdbcTemplate.update(
                "INSERT INTO revoked_jwt_tokens (jti, expires_at) VALUES (?, ?) ON CONFLICT (jti) DO NOTHING",
                jti,
                Timestamp.from(expiresAt)
        );
    }

    @Override
    public Map<String, Instant> loadActive(Instant now) {
        Map<String, Instant> active = new HashMap<>();
        jdbcTemplate.query(
                "SELECT jti, expires_at FROM revoked_jwt_tokens WHERE expires_at > ?",
                rs -> {
                    active.put(rs.getString("jti"), rs.getTimestamp("expires_at").toInstant());
                },
                Timestamp.from(now)
        );
        return active;
    }

    @Override
    public void deleteExpired(Instant now) {
        jdbcTemplate.update("DELETE FROM revoked_jwt_tokens WHERE expires_at <= ?", Timestamp.from(now));
    }
}
