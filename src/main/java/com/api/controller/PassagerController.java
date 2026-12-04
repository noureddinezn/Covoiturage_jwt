package com.api.controller;

import com.api.dto.request.PassagerRequestDTO;
import com.api.dto.response.PassagerResponseDTO;
import com.api.service.PassagerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/passagers")
@RequiredArgsConstructor
@Tag(name = "Passagers", description = "Gestion des passagers")
public class PassagerController {

    private final PassagerService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Creer un passager")
    public ResponseEntity<PassagerResponseDTO> createPassager(@Valid @RequestBody PassagerRequestDTO requestDTO) {
        return new ResponseEntity<>(service.savePassager(requestDTO), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un passager par son ID")
    public ResponseEntity<PassagerResponseDTO> getPassager(@PathVariable Long id) {
        return ResponseEntity.ok(service.getPassagerById(id));
    }

    @GetMapping
    @Operation(summary = "Lister tous les passagers")
    public ResponseEntity<List<PassagerResponseDTO>> getAllPassagers() {
        return ResponseEntity.ok(service.getAllPassagers());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un passager")
    public ResponseEntity<PassagerResponseDTO> updatePassager(@PathVariable Long id, @Valid @RequestBody PassagerRequestDTO requestDTO) {
        return ResponseEntity.ok(service.updatePassager(id, requestDTO));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un passager")
    public ResponseEntity<Void> deletePassager(@PathVariable Long id) {
        service.deletePassager(id);
        return ResponseEntity.noContent().build();
    }
}
