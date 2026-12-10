package com.api.controller;

import com.api.dto.request.VehiculeRequestDTO;
import com.api.dto.response.VehiculeResponseDTO;
import com.api.service.VehiculeService;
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
@RequestMapping("/api/vehicules")
@RequiredArgsConstructor
@Tag(name = "Vehicules", description = "Gestion des vehicules")
public class VehiculeController {

    private final VehiculeService service;

    @PostMapping
    @PreAuthorize("@ownership.ownsConducteur(#p0.conducteurId)")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Creer un vehicule")
    public ResponseEntity<VehiculeResponseDTO> createVehicule(@Valid @RequestBody VehiculeRequestDTO requestDTO) {
        return new ResponseEntity<>(service.saveVehicule(requestDTO), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ownership.ownsVehicule(#p0)")
    @Operation(summary = "Consulter un vehicule par son ID")
    public ResponseEntity<VehiculeResponseDTO> getVehicule(@PathVariable Long id) {
        return ResponseEntity.ok(service.getVehiculeById(id));
    }

    @GetMapping
    @Operation(summary = "Lister tous les vehicules")
    public ResponseEntity<List<VehiculeResponseDTO>> getAllVehicules() {
        return ResponseEntity.ok(service.getAllVehicules());
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ownership.ownsVehicule(#p0) and @ownership.ownsConducteur(#p1.conducteurId)")
    @Operation(summary = "Modifier un vehicule")
    public ResponseEntity<VehiculeResponseDTO> updateVehicule(@PathVariable Long id, @Valid @RequestBody VehiculeRequestDTO requestDTO) {
        return ResponseEntity.ok(service.updateVehicule(id, requestDTO));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ownership.ownsVehicule(#p0)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un vehicule")
    public ResponseEntity<Void> deleteVehicule(@PathVariable Long id) {
        service.deleteVehicule(id);
        return ResponseEntity.noContent().build();
    }
}
