package com.api.controller;

import com.api.dto.request.PassagerRequestDTO;
import com.api.dto.response.PassagerResponseDTO;
import com.api.dto.response.ProfilResumeDTO;
import com.api.service.PassagerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/passagers")
@RequiredArgsConstructor
@Tag(name = "Passagers", description = "Gestion des passagers")
public class PassagerController {

    private final PassagerService service;

    @PostMapping
    @PreAuthorize("hasRole('PASSAGER')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Creer un passager")
    public ResponseEntity<PassagerResponseDTO> createPassager(@Valid @RequestBody PassagerRequestDTO requestDTO) {
        return new ResponseEntity<>(service.savePassager(requestDTO), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ownership.ownsPassager(#p0)")
    @Operation(summary = "Consulter un passager par son ID")
    public ResponseEntity<PassagerResponseDTO> getPassager(@PathVariable Long id) {
        return ResponseEntity.ok(service.getPassagerById(id));
    }

    @GetMapping
    @Operation(summary = "Lister tous les passagers")
    public ResponseEntity<List<ProfilResumeDTO>> getAllPassagers(@RequestParam(name = "q", defaultValue = "") String recherche) {
        return ResponseEntity.ok(service.rechercherPassagers(recherche));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ownership.ownsPassager(#p0)")
    @Operation(summary = "Modifier un passager")
    public ResponseEntity<PassagerResponseDTO> updatePassager(@PathVariable Long id, @Valid @RequestBody PassagerRequestDTO requestDTO) {
        return ResponseEntity.ok(service.updatePassager(id, requestDTO));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ownership.ownsPassager(#p0)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un passager")
    public ResponseEntity<Void> deletePassager(@PathVariable Long id) {
        service.deletePassager(id);
        return ResponseEntity.noContent().build();
    }
}
