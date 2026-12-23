package com.campx.controller;

import com.campx.exception.BadRequestException;
import com.campx.exception.ResourceNotFoundException;
import com.campx.model.dto.RequestView;
import com.campx.model.user.User;
import com.campx.service.AuthService;
import com.campx.service.RequestService;
import com.campx.service.ValidationUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/requests")
public class RequestController {

    private static final Set<String> ALLOWED_ACTIONS =
            Set.of("accept", "reject", "cancel", "handover", "return", "dispute");
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final AuthService authService;
    private final RequestService requestService;
    private final ObjectMapper objectMapper;

    public RequestController(AuthService authService, RequestService requestService, ObjectMapper objectMapper) {
        this.authService = authService;
        this.requestService = requestService;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> create(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody Map<String, Object> body
    ) {
        User requester = authService.authenticate(authHeader);
        RequestService.CreateResult result = requestService.createRequest(requester, body);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status)
                .cacheControl(CacheControl.noStore())
                .body(Map.of("_id", result.id()));
    }

    @GetMapping
    public ResponseEntity<List<RequestView>> list(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(value = "role", required = false) String role
    ) {
        User user = authService.authenticate(authHeader);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(requestService.listRequests(user, role));
    }

    @RequestMapping(value = "/{id}/{action}", method = {RequestMethod.PATCH, RequestMethod.POST})
    public ResponseEntity<Map<String, String>> action(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable("id") String id,
            @PathVariable("action") String action,
            HttpServletRequest request
    ) {
        User user = authService.authenticate(authHeader);
        if (!ValidationUtils.isValidPathId(id) || !ALLOWED_ACTIONS.contains(action)) {
            throw new ResourceNotFoundException("Not found.");
        }
        Map<String, Object> body = readOptionalBody(action, request);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(requestService.performAction(user, id, action, body));
    }

    private Map<String, Object> readOptionalBody(String action, HttpServletRequest request) {
        String contentType = request.getContentType();
        boolean isJson = contentType != null && contentType.toLowerCase().startsWith("application/json");
        boolean needsBody = "dispute".equals(action) || "reject".equals(action) || ("return".equals(action) && isJson);
        if (!needsBody) {
            return Map.of();
        }
        try {
            byte[] raw = request.getInputStream().readAllBytes();
            if (raw.length == 0) {
                if ("dispute".equals(action)) {
                    throw new BadRequestException("Request body must be valid JSON.");
                }
                return Map.of();
            }
            Map<String, Object> parsed = objectMapper.readValue(raw, MAP_TYPE);
            return parsed == null ? Map.of() : parsed;
        } catch (IOException ex) {
            throw new BadRequestException("Request body must be valid JSON.");
        }
    }
}
