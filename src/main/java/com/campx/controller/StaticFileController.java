package com.campx.controller;

import com.campx.config.AppProperties;
import com.campx.exception.ResourceNotFoundException;
import com.campx.service.FileStorageService;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Serves the existing untouched frontend ({@code index.html}, {@code style.css}, {@code script.js})
 * and uploaded listing photos from {@code uploads/} with {@code X-Content-Type-Options: nosniff}.
 */
@RestController
public class StaticFileController {

    private final Path rootDir;
    private final FileStorageService fileStorageService;

    public StaticFileController(AppProperties properties, FileStorageService fileStorageService) {
        this.rootDir = properties.getRootDir().toAbsolutePath().normalize();
        this.fileStorageService = fileStorageService;
    }

    @GetMapping({"/", "/index.html"})
    public ResponseEntity<Resource> index() {
        return serveRootFile("index.html", "text/html; charset=utf-8");
    }

    @GetMapping("/style.css")
    public ResponseEntity<Resource> style() {
        return serveRootFile("style.css", "text/css; charset=utf-8");
    }

    @GetMapping("/script.js")
    public ResponseEntity<Resource> script() {
        return serveRootFile("script.js", "text/javascript; charset=utf-8");
    }

    @GetMapping("/uploads/{filename}")
    public ResponseEntity<Resource> upload(@PathVariable("filename") String filename) {
        FileStorageService.StoredFile stored = fileStorageService.loadUpload(filename);
        return ResponseEntity.ok()
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(stored.contentType()))
                .body(stored.resource());
    }

    private ResponseEntity<Resource> serveRootFile(String name, String contentType) {
        Path file = rootDir.resolve(name).normalize();
        if (!file.startsWith(rootDir) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("File not found.");
        }
        return ResponseEntity.ok()
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(contentType))
                .body(new PathResource(file));
    }
}
