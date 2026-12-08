package kz.kbtu.onlinecourses.identity.controller;

import jakarta.validation.Valid;
import kz.kbtu.onlinecourses.identity.dto.AuthResponse;
import kz.kbtu.onlinecourses.identity.dto.LoginRequest;
import kz.kbtu.onlinecourses.identity.dto.RegisterRequest;
import kz.kbtu.onlinecourses.identity.dto.UserResponse;
import kz.kbtu.onlinecourses.identity.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}
