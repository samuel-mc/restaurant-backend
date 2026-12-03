package com.platolisto.restaurant_backend.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JwtDenylistServiceTest {

    private JwtService jwtService;
    private JwtDenylistService denylistService;
    private InMemoryRevokedTokenStore store;
    private UserDetails userDetails;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", "AURb/z6vKSd0kHvQY/EnUgUEOaU1oZW5CiuuroWPdDwKyBBYWF4H2OkYR0hYXUhp");
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", 28_800_000L);
        ReflectionTestUtils.setField(jwtService, "wsTicketExpirationMs", 60_000L);
        ReflectionTestUtils.setField(jwtService, "impersonationExpirationMs", 1_800_000L);
        store = new InMemoryRevokedTokenStore();
        denylistService = new JwtDenylistService(jwtService, store);
        denylistService.afterSingletonsInstantiated();
        userDetails = new User("admin@platolisto.com", "password", Collections.emptyList());
    }

    @Test
    void revokeMakesTokenRevoked() {
        String token = jwtService.generateToken(userDetails, 1L, "ADMIN");
        assertThat(denylistService.isRevoked(token)).isFalse();

        denylistService.revoke(token);

        assertThat(denylistService.isRevoked(token)).isTrue();
        assertThat(denylistService.isJtiRevoked(jwtService.extractJti(token))).isTrue();
    }

    @Test
    void differentTokenNotAffected() {
        String a = jwtService.generateToken(userDetails, 1L, "ADMIN");
        String b = jwtService.generateToken(userDetails, 1L, "ADMIN");
        denylistService.revoke(a);
        assertThat(denylistService.isRevoked(b)).isFalse();
    }

    @Test
    void revocationSurvivesRestart() {
        String token = jwtService.generateToken(userDetails, 1L, "ADMIN");
        denylistService.revoke(token);

        // Nueva instancia (reinicio / deploy / apagado por inactividad) con el mismo store
        JwtDenylistService afterRestart = new JwtDenylistService(jwtService, store);
        afterRestart.afterSingletonsInstantiated();

        assertThat(afterRestart.isRevoked(token)).isTrue();
    }

    @Test
    void persistsRevocationUntilTokenExpiry() {
        String token = jwtService.generateToken(userDetails, 1L, "ADMIN");
        denylistService.revoke(token);

        assertThat(store.rows).containsKey(jwtService.extractJti(token));
        assertThat(store.rows.get(jwtService.extractJti(token)))
                .isEqualTo(jwtService.extractExpirationPublic(token).toInstant());
    }

    @Test
    void expiredRowsAreNotLoaded() {
        store.rows.put("old-jti", Instant.now().minusSeconds(5));
        JwtDenylistService fresh = new JwtDenylistService(jwtService, store);
        fresh.afterSingletonsInstantiated();

        assertThat(fresh.isJtiRevoked("old-jti")).isFalse();
    }

    @Test
    void storeFailureKeepsTokenRevokedInMemory() {
        RevokedTokenStore failing = new InMemoryRevokedTokenStore() {
            @Override
            public void save(String jti, Instant expiresAt) {
                throw new IllegalStateException("db down");
            }
        };
        JwtDenylistService service = new JwtDenylistService(jwtService, failing);
        service.afterSingletonsInstantiated();
        String token = jwtService.generateToken(userDetails, 1L, "ADMIN");

        service.revoke(token);

        assertThat(service.isRevoked(token)).isTrue();
    }

    private static class InMemoryRevokedTokenStore implements RevokedTokenStore {
        final Map<String, Instant> rows = new HashMap<>();

        @Override
        public void save(String jti, Instant expiresAt) {
            rows.putIfAbsent(jti, expiresAt);
        }

        @Override
        public Map<String, Instant> loadActive(Instant now) {
            Map<String, Instant> active = new HashMap<>();
            rows.forEach((jti, exp) -> {
                if (exp.isAfter(now)) {
                    active.put(jti, exp);
                }
            });
            return active;
        }

        @Override
        public void deleteExpired(Instant now) {
            rows.values().removeIf(exp -> !exp.isAfter(now));
        }
    }
}
