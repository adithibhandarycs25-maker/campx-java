package com.campx.controller;

import com.campx.exception.ResourceNotFoundException;
import com.campx.model.dto.ReportView;
import com.campx.model.user.User;
import com.campx.service.AdminService;
import com.campx.service.AuthService;
import com.campx.service.ValidationUtils;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AuthService authService;
    private final AdminService adminService;

    public AdminController(AuthService authService, AdminService adminService) {
        this.authService = authService;
        this.adminService = adminService;
    }

    @GetMapping("/reports")
    public ResponseEntity<Map<String, List<ReportView>>> reports(
            @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
        authService.requireAdmin(authHeader);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminService.listOpenReports());
    }

    @PostMapping("/requests/{id}/resolve")
    public ResponseEntity<Map<String, String>> resolve(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable("id") String id,
            @RequestBody Map<String, Object> body
    ) {
        User admin = authService.requireAdmin(authHeader);
        if (!ValidationUtils.isValidPathId(id)) {
            throw new ResourceNotFoundException("Not found.");
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminService.resolveReport(admin, id, body));
    }

    @PostMapping("/listings/{id}/hide")
    public ResponseEntity<Map<String, String>> hideListing(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable("id") String id,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        authService.requireAdmin(authHeader);
        if (!ValidationUtils.isValidPathId(id)) {
            throw new ResourceNotFoundException("Not found.");
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminService.hideListing(id, body));
    }

    @PostMapping("/users/{id}/suspend")
    public ResponseEntity<Map<String, String>> suspendUser(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable("id") String id,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        User admin = authService.requireAdmin(authHeader);
        if (!ValidationUtils.isValidPathId(id)) {
            throw new ResourceNotFoundException("Not found.");
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminService.suspendUser(admin, id, body));
    }

    @PostMapping("/users/{id}/restore")
    public ResponseEntity<Map<String, String>> restoreUser(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable("id") String id
    ) {
        User admin = authService.requireAdmin(authHeader);
        if (!ValidationUtils.isValidPathId(id)) {
            throw new ResourceNotFoundException("Not found.");
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminService.restoreUser(admin, id));
    }
}
