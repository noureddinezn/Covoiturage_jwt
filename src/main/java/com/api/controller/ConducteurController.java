package com.api.controller;

import com.api.dto.request.ConducteurRequestDTO;
import com.api.dto.response.ConducteurResponseDTO;
import com.api.dto.response.ProfilResumeDTO;
import com.api.service.ConducteurService;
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
@RequestMapping("/api/conducteurs")
@RequiredArgsConstructor
@Tag(name = "Conducteurs", description = "Gestion des conducteurs")
public class ConducteurController {

    private final ConducteurService service;

    @PostMapping
    @PreAuthorize("hasRole('CONDUCTEUR')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Creer un conducteur")
    public ResponseEntity<ConducteurResponseDTO> createConducteur(@Valid @RequestBody ConducteurRequestDTO requestDTO) {
        return new ResponseEntity<>(service.saveConducteur(requestDTO), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ownership.ownsConducteur(#p0)")
    @Operation(summary = "Consulter un conducteur par son ID")
    public ResponseEntity<ConducteurResponseDTO> getConducteur(@PathVariable Long id) {
        return ResponseEntity.ok(service.getConducteurById(id));
    }

    @GetMapping
    @Operation(summary = "Lister tous les conducteurs")
    public ResponseEntity<List<ProfilResumeDTO>> getAllConducteurs(@RequestParam(name = "q", defaultValue = "") String recherche) {
        return ResponseEntity.ok(service.rechercherConducteurs(recherche));
    }
    @PutMapping("/{id}")
    @PreAuthorize("@ownership.ownsConducteur(#p0)")
    @Operation(summary = "Modifier un conducteur")
    public ResponseEntity<ConducteurResponseDTO> updateConducteur(@PathVariable Long id, @Valid @RequestBody ConducteurRequestDTO requestDTO) {
        return ResponseEntity.ok(service.updateConducteur(id, requestDTO));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ownership.ownsConducteur(#p0)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un conducteur")
    public ResponseEntity<Void> deleteConducteur(@PathVariable Long id) {
        service.deleteConducteur(id);
        return ResponseEntity.noContent().build();
    }
}
