package com.api.controller;

import com.api.dto.request.TrajetRequestDTO;
import com.api.dto.response.TrajetResponseDTO;
import com.api.service.TrajetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/trajets")
@RequiredArgsConstructor
@Tag(name = "Trajets", description = "Gestion des trajets de covoiturage")
public class TrajetController {

    private final TrajetService service;

    @PostMapping
    @PreAuthorize("@ownership.ownsConducteur(#p0.conducteurId)")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Creer un trajet")
    public ResponseEntity<TrajetResponseDTO> createTrajet(@Valid @RequestBody TrajetRequestDTO requestDTO) {
        return new ResponseEntity<>(service.saveTrajet(requestDTO), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un trajet par son ID")
    public ResponseEntity<TrajetResponseDTO> getTrajet(@PathVariable Long id) {
        return ResponseEntity.ok(service.getTrajetById(id));
    }

    @GetMapping
    @Operation(summary = "Lister tous les trajets")
    public ResponseEntity<List<TrajetResponseDTO>> getAllTrajets() {
        return ResponseEntity.ok(service.getAllTrajets());
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ownership.ownsTrajet(#p0) and @ownership.ownsConducteur(#p1.conducteurId)")
    @Operation(summary = "Modifier un trajet")
    public ResponseEntity<TrajetResponseDTO> updateTrajet(@PathVariable Long id, @Valid @RequestBody TrajetRequestDTO requestDTO) {
        return ResponseEntity.ok(service.updateTrajet(id, requestDTO));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ownership.ownsTrajet(#p0)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un trajet")
    public ResponseEntity<Void> deleteTrajet(@PathVariable Long id) {
        service.deleteTrajet(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/terminer")
    @PreAuthorize("@ownership.ownsTrajet(#p0)")
    @Operation(summary = "Terminer un trajet")
    public ResponseEntity<TrajetResponseDTO> terminerTrajet(@PathVariable Long id) {
        return ResponseEntity.ok(service.terminerTrajet(id));
    }

    @PatchMapping("/{id}/annuler")
    @PreAuthorize("@ownership.ownsTrajet(#p0)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Annuler un trajet")
    public ResponseEntity<Void> annulerTrajet(@PathVariable Long id) {
        service.annulerTrajet(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @GetMapping("/recherche")
    @Operation(
            summary = "Rechercher des trajets par segment entre deux arrets",
            description = "Retourne les trajets publies passant par les deux villes, "
                    + "avec l'arret de depart avant l'arret d'arrivee. "
                    + "Les villes peuvent etre des arrets intermediaires. "
                    + "La recherche ignore les majuscules et les minuscules. "
                    + "Exemple : pour Casablanca -> Rabat -> Tanger, rechercher Rabat -> Tanger retrouve ce trajet.")
    public ResponseEntity<List<TrajetResponseDTO>> rechercherTrajets(
            @Parameter(description = "Ville de l'arret de depart du segment", example = "Rabat")
            @RequestParam("villeDepart") String villeDepart,
            @Parameter(description = "Ville de l'arret d'arrivee du segment", example = "Tanger")
            @RequestParam("villeArrivee") String villeArrivee) {
        return ResponseEntity.ok(service.rechercherTrajets(villeDepart, villeArrivee));
    }
}
