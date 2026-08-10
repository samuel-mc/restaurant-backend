package com.platolisto.restaurant_backend.storage;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Detecta tipo de imagen por magic bytes (no confiar en Content-Type del cliente)
 * y valida límites de tamaño/dimensiones leyendo los encabezados de cada formato
 * (sin decodificar el archivo completo, evitando bombas de descompresión).
 */
public final class ImageMagicBytes {

    /** Tope de tamaño de imagen subida (5 MB). */
    public static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

    /** Lado máximo (alto o ancho) en píxeles tras leer el encabezado. */
    public static final int MAX_DIMENSION_PX = 2048;

    /** Bytes de cabecera necesarios para leer dimensiones de todos los formatos soportados. */
    public static final int HEADER_BYTES = 64;

    public record DetectedImage(String contentType, String extension) {}

    public record ImageDimensions(int width, int height) {}

    private ImageMagicBytes() {}

    public static DetectedImage detect(byte[] header) {
        if (header == null || header.length < 3) {
            return null;
        }
        // JPEG: FF D8 FF
        if ((header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return new DetectedImage("image/jpeg", "jpg");
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (header.length >= 8
                && (header[0] & 0xFF) == 0x89
                && header[1] == 0x50
                && header[2] == 0x4E
                && header[3] == 0x47
                && header[4] == 0x0D
                && header[5] == 0x0A
                && header[6] == 0x1A
                && header[7] == 0x0A) {
            return new DetectedImage("image/png", "png");
        }
        // GIF87a / GIF89a
        if (header.length >= 6
                && header[0] == 'G'
                && header[1] == 'I'
                && header[2] == 'F'
                && header[3] == '8'
                && (header[4] == '7' || header[4] == '9')
                && header[5] == 'a') {
            return new DetectedImage("image/gif", "gif");
        }
        // WebP: RIFF....WEBP
        if (header.length >= 12
                && header[0] == 'R'
                && header[1] == 'I'
                && header[2] == 'F'
                && header[3] == 'F'
                && header[8] == 'W'
                && header[9] == 'E'
                && header[10] == 'B'
                && header[11] == 'P') {
            return new DetectedImage("image/webp", "webp");
        }
        return null;
    }

    public static String sanitizeFilename(String originalFilename, String extension) {
        String name = originalFilename == null || originalFilename.isBlank()
                ? "image"
                : originalFilename.trim();
        name = name.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (name.isBlank()) {
            name = "image";
        }
        String ext = extension == null ? "bin" : extension.toLowerCase(Locale.ROOT);
        return name + "." + ext;
    }

    /**
     * Valida el tamaño y las dimensiones de una imagen ya identificada por magic bytes.
     * Lanza {@link IllegalArgumentException} con mensaje en español si excede los límites.
     *
     * @param header Primeros {@link #HEADER_BYTES} bytes del archivo (o menos si es más corto).
     * @param fileSize Tamaño total del archivo en bytes.
     */
    public static void assertWithinLimits(byte[] header, long fileSize) {
        if (fileSize > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException(
                    "La imagen no puede superar " + (MAX_IMAGE_BYTES / (1024 * 1024)) + " MB."
            );
        }
        ImageDimensions dims = readDimensions(header);
        if (dims == null) {
            return;
        }
        if (dims.width() > MAX_DIMENSION_PX || dims.height() > MAX_DIMENSION_PX) {
            throw new IllegalArgumentException(
                    "La imagen no puede superar " + MAX_DIMENSION_PX + "x"
                            + MAX_DIMENSION_PX + " píxeles. La imagen mide "
                            + dims.width() + "x" + dims.height() + "."
            );
        }
    }

    /**
     * Lee las dimensiones (ancho × alto) desde la cabecera del archivo según su formato.
     * @return null si el formato no es reconocible o no se pudo extraer el dato.
     */
    public static ImageDimensions readDimensions(byte[] b) {
        if (b == null || b.length < 8) {
            return null;
        }
        // PNG: IHDR en bytes 16-23 (ancho big-endian en 16-19, alto en 20-23).
        if (b.length >= 24 && (b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47) {
            int w = be(b, 16);
            int h = be(b, 20);
            return w > 0 && h > 0 ? new ImageDimensions(w, h) : null;
        }
        // GIF: descriptor lógico en bytes 6-7 (ancho LE) y 8-9 (alto LE).
        if (b.length >= 10 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F') {
            int w = le(b, 6);
            int h = le(b, 8);
            return w > 0 && h > 0 ? new ImageDimensions(w, h) : null;
        }
        // JPEG: buscar marcadores SOF.
        if (b.length >= 4 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) {
            return readJpegDimensions(b);
        }
        // WebP: RIFF....WEBP + chunk VP8/VP8L/VP8X.
        if (b.length >= 30
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return readWebpDimensions(b);
        }
        return null;
    }

    private static ImageDimensions readJpegDimensions(byte[] b) {
        int i = 2;
        while (i + 9 < b.length) {
            if ((b[i] & 0xFF) != 0xFF) {
                i++;
                continue;
            }
            int marker = b[i + 1] & 0xFF;
            if (marker == 0xD8 || marker == 0x01 || marker == 0xD9) {
                return null; // SOI / TEM / EOI antes de un SOF: imposible
            }
            if (marker >= 0xD0 && marker <= 0xD7) {
                i += 2; // RSTn (sin longitud)
                continue;
            }
            if (i + 4 > b.length) {
                break;
            }
            int length = ((b[i + 2] & 0xFF) << 8) | (b[i + 3] & 0xFF);
            if (length < 2) {
                break;
            }
            boolean sof = marker >= 0xC0 && marker <= 0xCF
                    && marker != 0xC4 && marker != 0xC8 && marker != 0xCC;
            if (sof) {
                if (i + 9 > b.length) {
                    break;
                }
                int h = ((b[i + 5] & 0xFF) << 8) | (b[i + 6] & 0xFF);
                int w = ((b[i + 7] & 0xFF) << 8) | (b[i + 8] & 0xFF);
                return w > 0 && h > 0 ? new ImageDimensions(w, h) : null;
            }
            i += 2 + length;
        }
        return null;
    }

    private static ImageDimensions readWebpDimensions(byte[] b) {
        String fourCc = new String(b, 12, 4, StandardCharsets.US_ASCII);
        // El chunk empieza en el byte 12 (FourCC) + 4 bytes de tamaño → payload en 20.
        switch (fourCc) {
            case "VP8X": {
                if (b.length < 30) {
                    return null;
                }
                int w = 1 + ((b[24] & 0xFF) | ((b[25] & 0xFF) << 8) | ((b[26] & 0xFF) << 16));
                int h = 1 + ((b[27] & 0xFF) | ((b[28] & 0xFF) << 8) | ((b[29] & 0xFF) << 16));
                return w > 0 && h > 0 ? new ImageDimensions(w, h) : null;
            }
            case "VP8L": {
                if (b.length < 25 || (b[20] & 0xFF) != 0x2F) {
                    return null;
                }
                long bits = (b[21] & 0xFFL)
                        | ((b[22] & 0xFFL) << 8)
                        | ((b[23] & 0xFFL) << 16)
                        | ((b[24] & 0xFFL) << 24);
                int w = (int) ((bits & 0x3FFF) + 1);
                int h = (int) (((bits >> 14) & 0x3FFF) + 1);
                return w > 0 && h > 0 ? new ImageDimensions(w, h) : null;
            }
            case "VP8 ": {
                if (b.length < 30) {
                    return null;
                }
                int p = 20;
                if ((b[p] & 0xFF) != 0x00) {
                    return null; // bit de key-frame no activo → ancho en sub-frame (ignorado)
                }
                if ((b[p + 3] & 0xFF) == 0x9D && (b[p + 4] & 0xFF) == 0x01 && (b[p + 5] & 0xFF) == 0x2A) {
                    int w = (b[p + 6] & 0xFF) | ((b[p + 7] & 0xFF) << 8);
                    int h = (b[p + 8] & 0xFF) | ((b[p + 9] & 0xFF) << 8);
                    return w > 0 && h > 0 ? new ImageDimensions(w, h) : null;
                }
                return null;
            }
            default:
                return null;
        }
    }

    private static int be(byte[] b, int offset) {
        return ((b[offset] & 0xFF) << 24)
                | ((b[offset + 1] & 0xFF) << 16)
                | ((b[offset + 2] & 0xFF) << 8)
                | (b[offset + 3] & 0xFF);
    }

    private static int le(byte[] b, int offset) {
        return (b[offset] & 0xFF) | ((b[offset + 1] & 0xFF) << 8);
    }
}
