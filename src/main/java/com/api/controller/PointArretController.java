package com.api.controller;

import com.api.dto.request.PointArretRequestDTO;
import com.api.dto.response.PointArretResponseDTO;
import com.api.service.PointArretService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/points-arret")
@RequiredArgsConstructor
@Tag(name = "Points d'arret", description = "Gestion des points d'arret")
public class PointArretController {

    private final PointArretService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Creer un point d'arret")
    public ResponseEntity<PointArretResponseDTO> createPointArret(@Valid @RequestBody PointArretRequestDTO requestDTO) {
        return new ResponseEntity<>(service.savePointArret(requestDTO), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un point d'arret par son ID")
    public ResponseEntity<PointArretResponseDTO> getPointArret(@PathVariable Long id) {
        return ResponseEntity.ok(service.getPointArretById(id));
    }

    @GetMapping
    @Operation(summary = "Lister tous les points d'arret")
    public ResponseEntity<List<PointArretResponseDTO>> getAllPointsArret() {
        return ResponseEntity.ok(service.getAllPointsArret());
    }

    @GetMapping("/trajet/{trajetId}")
    @Operation(summary = "Lister les points d'arret d'un trajet")
    public ResponseEntity<List<PointArretResponseDTO>> getPointsArretByTrajetId(@PathVariable Long trajetId) {
        return ResponseEntity.ok(service.getPointsArretByTrajetId(trajetId));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un point d'arret")
    public ResponseEntity<PointArretResponseDTO> updatePointArret(@PathVariable Long id, @Valid @RequestBody PointArretRequestDTO requestDTO) {
        return ResponseEntity.ok(service.updatePointArret(id, requestDTO));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un point d'arret")
    public ResponseEntity<Void> deletePointArret(@PathVariable Long id) {
        service.deletePointArret(id);
        return ResponseEntity.noContent().build();
    }
}
