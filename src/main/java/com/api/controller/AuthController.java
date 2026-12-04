package com.api.controller;

import com.api.dto.AuthResponseDTO;
import com.api.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register/conducteur")
    public ResponseEntity<AuthResponseDTO> registerConducteur(@Valid @RequestBody RegisterRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.registerConducteur(request));
    }

    @PostMapping("/register/passager")
    public ResponseEntity<AuthResponseDTO> registerPassager(@Valid @RequestBody RegisterRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.registerPassager(request));
    }
}