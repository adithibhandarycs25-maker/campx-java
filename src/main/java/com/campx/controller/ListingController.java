package com.campx.controller;

import com.campx.exception.BadRequestException;
import com.campx.exception.ResourceNotFoundException;
import com.campx.exception.UnsupportedMediaException;
import com.campx.model.dto.BookedDateRange;
import com.campx.model.dto.ListingView;
import com.campx.model.dto.PagedResult;
import com.campx.model.user.User;
import com.campx.service.AuthService;
import com.campx.service.ListingService;
import com.campx.service.ValidationUtils;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/listings")
public class ListingController {

    private final AuthService authService;
    private final ListingService listingService;

    public ListingController(AuthService authService, ListingService listingService) {
        this.authService = authService;
        this.listingService = listingService;
    }

    @GetMapping
    public ResponseEntity<PagedResult<ListingView>> browse(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(value = "page", required = false) String page,
            @RequestParam(value = "limit", required = false) String limit,
            @RequestParam(value = "sort", required = false) String sort,
            @RequestParam(value = "type", required = false) String type,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "q", required = false) String query
    ) {
        authService.authenticate(authHeader);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(listingService.browse(page, limit, sort, type, category, query));
    }

    @GetMapping("/{id}/availability")
    public ResponseEntity<Map<String, List<BookedDateRange>>> availability(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable("id") String id
    ) {
        authService.authenticate(authHeader);
        if (!ValidationUtils.isValidPathId(id)) {
            throw new ResourceNotFoundException("Not found.");
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(listingService.availability(id));
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> create(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            HttpServletRequest request
    ) {
        User owner = authService.authenticate(authHeader);
        if (!(request instanceof MultipartHttpServletRequest multipart)) {
            throw new UnsupportedMediaException("Listings must be submitted as multipart form data.");
        }

        List<MultipartFile> imageFiles = new ArrayList<>();
        for (Map.Entry<String, List<MultipartFile>> entry : multipart.getMultiFileMap().entrySet()) {
            if (!"images".equals(entry.getKey())) {
                throw new BadRequestException("Choose up to 4 item photos.");
            }
            for (MultipartFile file : entry.getValue()) {
                if (file != null && !file.isEmpty()) {
                    imageFiles.add(file);
                }
            }
        }
        if (imageFiles.size() > 4) {
            throw new BadRequestException("Choose up to 4 item photos.");
        }

        Map<String, String> result = listingService.createListing(
                owner,
                multipart.getParameter("title"),
                multipart.getParameter("description"),
                multipart.getParameter("category"),
                multipart.getParameter("type"),
                multipart.getParameter("price"),
                multipart.getParameter("deposit"),
                multipart.getParameter("condition"),
                multipart.getParameter("pickupLocation"),
                imageFiles
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(result);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> delete(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable("id") String id
    ) {
        User user = authService.authenticate(authHeader);
        if (!ValidationUtils.isValidPathId(id)) {
            throw new ResourceNotFoundException("Not found.");
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(listingService.deleteListing(user, id));
    }
}
