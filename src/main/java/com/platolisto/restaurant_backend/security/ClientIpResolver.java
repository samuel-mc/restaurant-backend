package com.platolisto.restaurant_backend.security;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Pattern;

/**
 * Resuelve la IP del cliente para rate limits y bloqueos de login.
 *
 * <p>Nunca usa {@code X-Forwarded-For}: Render no limpia el valor que envía el
 * cliente (solo agrega al final), así que su primera entrada es falsificable y la
 * última suele ser un nodo de Cloudflare compartido por muchos usuarios.</p>
 *
 * <p>Orden de resolución:</p>
 * <ol>
 *   <li><b>BFF de Next.js</b>: si la petición trae {@value #PROXY_TOKEN_HEADER} igual a
 *       {@code application.security.internal-proxy-token}, se usa {@value #FORWARDED_CLIENT_IP_HEADER}.
 *       Sin esto, todas las llamadas server-side de Vercel compartirían una sola IP.</li>
 *   <li><b>Cabecera del edge</b>: con {@code trust-forwarded-headers=true}, la cabecera
 *       configurada en {@code application.security.client-ip-header} (p. ej.
 *       {@code CF-Connecting-IP}), que el edge sobrescribe en cada petición.</li>
 *   <li>{@code request.getRemoteAddr()}.</li>
 * </ol>
 */
@Slf4j
@Component
public class ClientIpResolver {

    /** Secreto compartido con el servidor de Next.js (nunca llega al navegador). */
    public static final String PROXY_TOKEN_HEADER = "X-PL-Proxy-Token";

    /** IP real del usuario final, reenviada por el servidor de Next.js. */
    public static final String FORWARDED_CLIENT_IP_HEADER = "X-PL-Client-IP";

    private static final int MIN_PROXY_TOKEN_LENGTH = 32;

    /** Solo dígitos, hex, ':' y '.' (IPv4 / IPv6). Evita claves arbitrarias en los mapas de rate limit. */
    private static final Pattern IP_LITERAL = Pattern.compile("^[0-9A-Fa-f:.]{2,45}$");

    private final boolean trustForwardedHeaders;
    private final String clientIpHeader;
    private final byte[] internalProxyToken;

    public ClientIpResolver(
            @Value("${application.security.trust-forwarded-headers:false}") boolean trustForwardedHeaders,
            @Value("${application.security.client-ip-header:}") String clientIpHeader,
            @Value("${application.security.internal-proxy-token:}") String internalProxyToken
    ) {
        this.trustForwardedHeaders = trustForwardedHeaders;
        this.clientIpHeader = clientIpHeader == null ? "" : clientIpHeader.trim();

        String token = internalProxyToken == null ? "" : internalProxyToken.trim();
        if (!token.isEmpty() && token.length() < MIN_PROXY_TOKEN_LENGTH) {
            throw new IllegalStateException(
                    "application.security.internal-proxy-token / INTERNAL_PROXY_TOKEN debe tener al menos "
                            + MIN_PROXY_TOKEN_LENGTH + " caracteres (p. ej. openssl rand -hex 32)."
            );
        }
        this.internalProxyToken = token.isEmpty() ? null : token.getBytes(StandardCharsets.UTF_8);

        if (this.trustForwardedHeaders && this.clientIpHeader.isEmpty()) {
            log.warn("trust-forwarded-headers=true sin application.security.client-ip-header: "
                    + "se usará la IP de la conexión (remoteAddr).");
        }
    }

    public String resolve(HttpServletRequest request) {
        String fromProxy = fromTrustedProxy(request);
        if (fromProxy != null) {
            log.debug("IP cliente desde BFF ({}): {}", FORWARDED_CLIENT_IP_HEADER, fromProxy);
            return fromProxy;
        }

        if (trustForwardedHeaders && !clientIpHeader.isEmpty()) {
            String fromEdge = normalize(request.getHeader(clientIpHeader));
            if (fromEdge != null) {
                log.debug("IP cliente desde {}: {}", clientIpHeader, fromEdge);
                return fromEdge;
            }
        }

        String remote = request.getRemoteAddr();
        log.debug("IP cliente desde remoteAddr: {}", remote);
        return remote != null && !remote.isBlank() ? remote : "unknown";
    }

    private String fromTrustedProxy(HttpServletRequest request) {
        if (internalProxyToken == null) {
            return null;
        }
        String presented = request.getHeader(PROXY_TOKEN_HEADER);
        if (presented == null || presented.isBlank()) {
            return null;
        }
        boolean valid = MessageDigest.isEqual(
                internalProxyToken,
                presented.trim().getBytes(StandardCharsets.UTF_8)
        );
        if (!valid) {
            log.warn("{} inválido: se ignora {}", PROXY_TOKEN_HEADER, FORWARDED_CLIENT_IP_HEADER);
            return null;
        }
        return normalize(request.getHeader(FORWARDED_CLIENT_IP_HEADER));
    }

    private static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        return IP_LITERAL.matcher(value).matches() ? value : null;
    }
}
