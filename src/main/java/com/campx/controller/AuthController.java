package com.campx.controller;

import com.campx.model.dto.UserView;
import com.campx.model.user.User;
import com.campx.service.AuthService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, Object> body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(authService.register(body));
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(authService.login(body));
    }

    @GetMapping("/me")
    public ResponseEntity<UserView> me(
            @RequestHeader(value = "Authorization", required = false) String authHeader
    ) {
        User user = authService.authenticate(authHeader);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(authService.getCurrentUserView(user));
    }

    @PostMapping("/password")
    public ResponseEntity<Map<String, Object>> changePassword(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody Map<String, Object> body
    ) {
        User user = authService.authenticate(authHeader);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(authService.changePassword(user, body));
    }

    @PostMapping("/recovery/lookup")
    public ResponseEntity<Map<String, Object>> lookupRecovery(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(authService.lookupRecovery(body));
    }

    @PostMapping("/recovery/reset")
    public ResponseEntity<Map<String, Object>> resetRecovery(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(authService.resetRecovery(body));
    }
}
