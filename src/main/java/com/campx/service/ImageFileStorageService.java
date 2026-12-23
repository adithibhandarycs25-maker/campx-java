package com.campx.service;

import com.campx.config.AppProperties;
import com.campx.exception.BadRequestException;
import com.campx.exception.FileStorageException;
import com.campx.exception.ResourceNotFoundException;
import org.springframework.core.io.PathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Disk-backed implementation of {@link FileStorageService} storing photos in {@code uploads/}.
 * Validates both Content-Type and magic bytes (JPG, PNG, WebP) and guards against path traversal.
 */
@Service
public class ImageFileStorageService implements FileStorageService {

    public static final long MAX_IMAGE_SIZE_BYTES = 3L * 1024L * 1024L;
    public static final int MAX_IMAGES_PER_LISTING = 4;

    private static final byte[] PNG_MAGIC = new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10};
    private static final Map<String, String> EXTENSION_MIME = Map.of(
            ".jpg", "image/jpeg",
            ".png", "image/png",
            ".webp", "image/webp"
    );

    private final Path uploadDir;

    public ImageFileStorageService(AppProperties properties) {
        this.uploadDir = properties.getUploadDir().toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.uploadDir);
        } catch (IOException ex) {
            throw new FileStorageException("Could not initialize upload directory.", ex);
        }
    }

    @Override
    public List<String> saveListingImages(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return List.of();
        }
        List<MultipartFile> nonEmpty = files.stream()
                .filter(file -> file != null && !file.isEmpty())
                .toList();
        if (nonEmpty.size() > MAX_IMAGES_PER_LISTING) {
            throw new BadRequestException("Choose up to 4 item photos.");
        }

        List<String> savedPaths = new ArrayList<>();
        try {
            for (MultipartFile file : nonEmpty) {
                if (file.getSize() > MAX_IMAGE_SIZE_BYTES) {
                    throw new BadRequestException("Each photo must be a valid JPG, PNG, or WebP under 3 MB.");
                }
                byte[] bytes = file.getBytes();
                String contentType = file.getContentType() == null ? "" : file.getContentType().trim().toLowerCase();
                String ext = detectImageExtension(contentType, bytes);
                if (ext == null) {
                    throw new BadRequestException("Each photo must be a valid JPG, PNG, or WebP under 3 MB.");
                }
                String filename = ValidationUtils.newId() + ext;
                Path destination = uploadDir.resolve(filename).normalize();
                if (!destination.startsWith(uploadDir)) {
                    throw new BadRequestException("Invalid upload filename.");
                }
                Files.write(destination, bytes, StandardOpenOption.CREATE_NEW);
                savedPaths.add("/uploads/" + filename);
            }
            return savedPaths;
        } catch (RuntimeException ex) {
            deleteQuietly(savedPaths);
            throw ex;
        } catch (IOException ex) {
            deleteQuietly(savedPaths);
            throw new FileStorageException("Could not save uploaded image.", ex);
        }
    }

    @Override
    public void deleteQuietly(List<String> storedPublicPaths) {
        if (storedPublicPaths == null) {
            return;
        }
        for (String publicPath : storedPublicPaths) {
            if (publicPath == null || publicPath.isBlank()) continue;
            try {
                Path fileName = Path.of(publicPath).getFileName();
                if (fileName == null) continue;
                Path target = uploadDir.resolve(fileName).normalize();
                if (target.startsWith(uploadDir)) {
                    Files.deleteIfExists(target);
                }
            } catch (IOException ignored) {
                // Best-effort cleanup on rollback
            }
        }
    }

    @Override
    public StoredFile loadUpload(String filename) {
        if (filename == null || filename.isBlank() || filename.contains("/") || filename.contains("\\") || filename.contains("..")) {
            throw new ResourceNotFoundException("File not found.");
        }
        Path baseName = Path.of(filename).getFileName();
        if (baseName == null || !baseName.toString().equals(filename)) {
            throw new ResourceNotFoundException("File not found.");
        }
        Path target = uploadDir.resolve(baseName).normalize();
        if (!target.startsWith(uploadDir) || !Files.isRegularFile(target)) {
            throw new ResourceNotFoundException("File not found.");
        }
        String lower = filename.toLowerCase();
        String contentType = "application/octet-stream";
        for (Map.Entry<String, String> entry : EXTENSION_MIME.entrySet()) {
            if (lower.endsWith(entry.getKey())) {
                contentType = entry.getValue();
                break;
            }
        }
        return new StoredFile(new PathResource(target), contentType);
    }

    public static String detectImageExtension(String contentType, byte[] data) {
        if (data == null) return null;
        if ("image/jpeg".equals(contentType)
                && data.length >= 3
                && (data[0] & 0xff) == 0xff
                && (data[1] & 0xff) == 0xd8
                && (data[2] & 0xff) == 0xff) {
            return ".jpg";
        }
        if ("image/png".equals(contentType)
                && data.length >= 8
                && Arrays.equals(Arrays.copyOfRange(data, 0, 8), PNG_MAGIC)) {
            return ".png";
        }
        if ("image/webp".equals(contentType)
                && data.length >= 12
                && "RIFF".equals(new String(data, 0, 4, StandardCharsets.US_ASCII))
                && "WEBP".equals(new String(data, 8, 4, StandardCharsets.US_ASCII))) {
            return ".webp";
        }
        return null;
    }
}
