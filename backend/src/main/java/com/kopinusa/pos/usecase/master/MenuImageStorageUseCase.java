package com.kopinusa.pos.usecase.master;

import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class MenuImageStorageUseCase {

    public static final long MAX_FILE_SIZE_BYTES = 2L * 1024 * 1024;
    private static final String PUBLIC_PREFIX = "/api/v1/uploads/menu/";
    private static final Pattern SAFE_FILENAME = Pattern.compile("^[a-f0-9-]+\\.(png|jpg|webp)$");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/png",
            "image/jpeg",
            "image/jpg",
            "image/webp"
    );

    private final Path uploadRoot;

    public MenuImageStorageUseCase(
            @Value("${kopinusa.media.upload-dir:./uploads/menu}") String uploadDir
    ) {
        this.uploadRoot = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    public String storeMenuImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessRuleException("FILE_REQUIRED", "Image file is required");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BusinessRuleException("FILE_TOO_LARGE", "Image file must be at most 2 MB");
        }

        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()) {
            String normalizedType = contentType.toLowerCase(Locale.ROOT).split(";")[0].trim();
            if (!ALLOWED_MIME_TYPES.contains(normalizedType)) {
                throw new BusinessRuleException(
                        "INVALID_FILE_TYPE",
                        "Only PNG, JPG, and WebP images are allowed"
                );
            }
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BusinessRuleException("FILE_READ_ERROR", "Unable to read uploaded image file");
        }

        String extension = detectExtensionByMagicBytes(bytes);
        if (extension == null) {
            throw new BusinessRuleException(
                    "INVALID_FILE_TYPE",
                    "Only PNG, JPG, and WebP images are allowed"
            );
        }

        // ignore client-supplied filename completely to prevent path traversal
        String safeFileName = UUID.randomUUID() + extension;
        Path target = uploadRoot.resolve(safeFileName).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new BusinessRuleException("INVALID_FILE_PATH", "Invalid target path");
        }

        try {
            Files.createDirectories(uploadRoot);
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new BusinessRuleException("FILE_STORAGE_ERROR", "Failed to store menu image");
        }

        return PUBLIC_PREFIX + safeFileName;
    }

    public LoadedMenuImage loadMenuImage(String filename) {
        if (filename == null || !SAFE_FILENAME.matcher(filename).matches()) {
            throw new ResourceNotFoundException("MENU_IMAGE_NOT_FOUND", "Menu image not found");
        }

        Path target = uploadRoot.resolve(filename).normalize();
        if (!target.startsWith(uploadRoot) || !Files.isRegularFile(target)) {
            throw new ResourceNotFoundException("MENU_IMAGE_NOT_FOUND", "Menu image not found");
        }

        try {
            Resource resource = new UrlResource(target.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException("MENU_IMAGE_NOT_FOUND", "Menu image not found");
            }
            return new LoadedMenuImage(resource, resolveMediaType(filename));
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("MENU_IMAGE_NOT_FOUND", "Menu image not found");
        }
    }

    private MediaType resolveMediaType(String filename) {
        if (filename.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (filename.endsWith(".webp")) {
            return MediaType.parseMediaType("image/webp");
        }
        return MediaType.IMAGE_JPEG;
    }

    private String detectExtensionByMagicBytes(byte[] bytes) {
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return ".png";
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return ".jpg";
        }
        if (bytes.length >= 12
                && bytes[0] == 'R'
                && bytes[1] == 'I'
                && bytes[2] == 'F'
                && bytes[3] == 'F'
                && bytes[8] == 'W'
                && bytes[9] == 'E'
                && bytes[10] == 'B'
                && bytes[11] == 'P') {
            return ".webp";
        }
        return null;
    }

    public record LoadedMenuImage(Resource resource, MediaType mediaType) {
    }
}
