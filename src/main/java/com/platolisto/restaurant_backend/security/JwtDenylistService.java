package com.platolisto.restaurant_backend.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Date;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Revocación de JWT por {@code jti}.
 *
 * <p>La consulta en cada request ({@link #isRevoked}) usa solo memoria. Cada logout se
 * escribe además en Postgres ({@link RevokedTokenStore}) y al arrancar se recargan las
 * revocaciones vigentes, así que un token cerrado con logout sigue inválido tras un
 * deploy o un apagado por inactividad de Render.</p>
 *
 * <p><b>Supone una sola instancia</b>: una revocación hecha en otra instancia no se
 * vería aquí hasta el siguiente arranque. Antes de escalar a varias instancias,
 * consultar el store en cada request o mover la denylist a Redis.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class JwtDenylistService implements SmartInitializingSingleton {

    private final JwtService jwtService;
    private final RevokedTokenStore revokedTokenStore;

    /** jti → instante en que el token habría expirado (ya no hace falta retenerlo). */
    private final ConcurrentHashMap<String, Instant> revokedUntil = new ConcurrentHashMap<>();

    /**
     * Carga las revocaciones vigentes antes de que el servidor web acepte peticiones
     * (después de Flyway). Si la base no responde, el arranque falla: mejor no levantar
     * que aceptar tokens revocados.
     */
    @Override
    public void afterSingletonsInstantiated() {
        Instant now = Instant.now();
        Map<String, Instant> active = revokedTokenStore.loadActive(now);
        revokedUntil.putAll(active);
        log.info("Denylist JWT cargada: {} revocaciones vigentes", active.size());
    }

    /**
     * Marca el token como inválido hasta su {@code exp}.
     * Tokens sin {@code jti} (legado) no se pueden revocar.
     */
    public void revoke(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        String jti;
        Instant until;
        try {
            jti = jwtService.extractJti(token);
            if (jti == null || jti.isBlank()) {
                log.debug("Logout sin jti: no se puede revocar el token.");
                return;
            }
            Date exp = jwtService.extractExpirationPublic(token);
            until = exp != null ? exp.toInstant() : Instant.now().plusSeconds(60);
            if (until.isBefore(Instant.now())) {
                return;
            }
        } catch (Exception e) {
            log.debug("No se pudo revocar JWT: {}", e.getMessage());
            return;
        }

        cleanupExpired();
        revokedUntil.put(jti, until);
        log.info("JWT revocado (jti={})", jti);

        try {
            revokedTokenStore.save(jti, until);
            revokedTokenStore.deleteExpired(Instant.now());
        } catch (Exception e) {
            // Sigue revocado en memoria; solo se perdería si la app reinicia antes de que expire.
            log.error("No se pudo persistir la revocación del JWT (jti={}): {}", jti, e.getMessage());
        }
    }

    public boolean isRevoked(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            String jti = jwtService.extractJti(token);
            if (jti == null || jti.isBlank()) {
                return false;
            }
            return isJtiRevoked(jti);
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isJtiRevoked(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        cleanupExpired();
        Instant until = revokedUntil.get(jti);
        if (until == null) {
            return false;
        }
        if (until.isBefore(Instant.now())) {
            revokedUntil.remove(jti, until);
            return false;
        }
        return true;
    }

    private void cleanupExpired() {
        Instant now = Instant.now();
        Iterator<Map.Entry<String, Instant>> it = revokedUntil.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Instant> entry = it.next();
            if (entry.getValue().isBefore(now)) {
                it.remove();
            }
        }
    }
}
