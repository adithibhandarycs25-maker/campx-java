package com.campx.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Abstraction for storing, deleting, and retrieving uploaded listing images via File I/O.
 */
public interface FileStorageService {

    List<String> saveListingImages(List<MultipartFile> files);

    void deleteQuietly(List<String> storedPublicPaths);

    StoredFile loadUpload(String filename);

    record StoredFile(Resource resource, String contentType) {}
}
