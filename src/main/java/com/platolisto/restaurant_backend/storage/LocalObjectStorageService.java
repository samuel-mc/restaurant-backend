package com.platolisto.restaurant_backend.storage;

import com.platolisto.restaurant_backend.exception.StorageException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.UUID;

/**
 * Fallback local cuando R2 está desactivado ({@code cloudflare.r2.enabled=false}).
 */
@Service
@ConditionalOnProperty(
        prefix = "cloudflare.r2",
        name = "enabled",
        havingValue = "false",
        matchIfMissing = true
)
@Slf4j
public class LocalObjectStorageService implements ObjectStorageService {

    private final Path rootDirectory;
    private final String publicBaseUrl;

    public LocalObjectStorageService(
            @Value("${application.storage.local-root:uploads}") String localRoot,
            @Value("${application.storage.public-base-url:http://localhost:8080}") String publicBaseUrl
    ) throws IOException {
        this.rootDirectory = Path.of(localRoot).toAbsolutePath().normalize();
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
        Files.createDirectories(this.rootDirectory);
        log.info("Almacenamiento local de imágenes en {}", this.rootDirectory);
    }

    @Override
    public String uploadImage(MultipartFile file, String tenantSlug) {
        return uploadToFolder(file, tenantSlug, "products");
    }

    @Override
    public String uploadBrandAsset(MultipartFile file, String tenantSlug, String folder) {
        return uploadToFolder(file, tenantSlug, sanitizeFolder(folder));
    }

    private String uploadToFolder(MultipartFile file, String tenantSlug, String folder) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("El archivo de imagen está vacío.");
        }
        if (tenantSlug == null || tenantSlug.isBlank()) {
            throw new IllegalArgumentException("El tenantSlug es requerido para subir la imagen.");
        }

        byte[] header = readHeader(file);
        ImageMagicBytes.DetectedImage detected = ImageMagicBytes.detect(header);
        if (detected == null) {
            throw new IllegalArgumentException(
                    "Formato de imagen no soportado. Usa JPG, PNG, WEBP o GIF."
            );
        }
        ImageMagicBytes.assertWithinLimits(header, file.getSize());

        String safeName = ImageMagicBytes.sanitizeFilename(file.getOriginalFilename(), detected.extension());
        String relativeKey = "tenants/%s/%s/%s-%s".formatted(
                tenantSlug.trim().toLowerCase(Locale.ROOT),
                folder,
                UUID.randomUUID(),
                safeName
        );

        Path destination = rootDirectory.resolve(relativeKey).normalize();
        if (!destination.startsWith(rootDirectory)) {
            throw new StorageException("Ruta de almacenamiento inválida.");
        }

        try {
            Files.createDirectories(destination.getParent());
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new StorageException("No se pudo guardar la imagen.", ex);
        }

        String publicUrl = publicBaseUrl + "/media/" + relativeKey;
        log.info("Imagen guardada localmente: {}", publicUrl);
        return publicUrl;
    }

    private static byte[] readHeader(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] header = in.readNBytes(ImageMagicBytes.HEADER_BYTES);
            if (header.length == 0) {
                throw new IllegalArgumentException("El archivo de imagen está vacío.");
            }
            return header;
        } catch (IOException ex) {
            throw new StorageException("No se pudo leer el archivo de imagen.", ex);
        }
    }

    private static String sanitizeFolder(String folder) {
        if (folder == null || folder.isBlank()) {
            return "brand";
        }
        String cleaned = folder.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
        return cleaned.isBlank() ? "brand" : cleaned;
    }
}
