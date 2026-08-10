package com.platolisto.restaurant_backend.util;

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

/**
 * Sanitización central de texto libre (XSS).
 * <p>
 * Los textos que llegan del público (notas de pedido, comentarios de feedback,
 * llamadas de mesa) se almacenan, se reenvían por WebSocket y se renderizan en
 * la UI de cocina/caja/inbox. React escapa por defecto, pero conviene neutralizar
 * HTML en el backend como defensa en profundidad para cualquier consumidor que
 * no escape (impresión KDS, reportes, export, otros clientes STOMP).
 * <p>
 * La política permite cero etiquetas: elimina todo HTML/script y conserva el
 * texto visible. El sanitizador codifica las entidades; se decodifican de vuelta
 * porque aquí se almacena texto plano (React no vuelve a codificar al renderizar).
 */
public final class Sanitize {

    /** Sin tags permitidos: elimina todo HTML, conserva el texto visible. */
    private static final PolicyFactory PLAIN = new HtmlPolicyBuilder().toFactory();

    private Sanitize() {}

    /**
     * Neutraliza HTML manteniendo el texto visible. Devuelve {@code null} si la
     * entrada es {@code null}; recorta espacios al final.
     */
    public static String plainText(String raw) {
        if (raw == null) {
            return null;
        }
        String clean = PLAIN.sanitize(raw);
        return clean == null ? null : unescape(clean).trim();
    }

    /** Decodifica las entidades que produce el sanitizador (texto plano). */
    private static String unescape(String value) {
        return value
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ");
    }
}
