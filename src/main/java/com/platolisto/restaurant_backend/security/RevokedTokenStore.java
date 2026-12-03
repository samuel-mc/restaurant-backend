package com.platolisto.restaurant_backend.security;

import java.time.Instant;
import java.util.Map;

/**
 * Persistencia de los {@code jti} revocados (logout) para que sobrevivan reinicios.
 * {@link JwtDenylistService} mantiene la copia en memoria que se consulta en cada request.
 */
public interface RevokedTokenStore {

    /** Guarda el jti revocado hasta {@code expiresAt}. Idempotente. */
    void save(String jti, Instant expiresAt);

    /** jti → expiración de las revocaciones aún vigentes en {@code now}. */
    Map<String, Instant> loadActive(Instant now);

    /** Elimina las revocaciones cuyo token ya expiró. */
    void deleteExpired(Instant now);
}
