package com.api.controller;

import com.api.dto.ReservationRequestDTO;
import com.api.dto.response.ReservationResponseDTO;
import com.api.service.ReservationService;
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
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
@Tag(name = "Reservations", description = "Gestion des reservations")
public class ReservationController {

    private final ReservationService service;

    @PostMapping
    @PreAuthorize("@ownership.ownsPassager(#p0.passagerId)")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Creer une reservation")
    public ResponseEntity<ReservationResponseDTO> createReservation(@Valid @RequestBody ReservationRequestDTO requestDTO) {
        return new ResponseEntity<>(service.saveReservation(requestDTO), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@ownership.canReadReservation(#p0)")
    @Operation(summary = "Consulter une reservation par son ID")
    public ResponseEntity<ReservationResponseDTO> getReservation(@PathVariable Long id) {
        return ResponseEntity.ok(service.getReservationById(id));
    }

    @GetMapping
    @Operation(summary = "Lister toutes les reservations")
    public ResponseEntity<List<ReservationResponseDTO>> getAllReservations() {
        return ResponseEntity.ok(service.getAllReservations());
    }

    @PutMapping("/{id}")
    @PreAuthorize("@ownership.ownsReservation(#p0) and @ownership.ownsPassager(#p1.passagerId)")
    @Operation(summary = "Modifier une reservation")
    public ResponseEntity<ReservationResponseDTO> updateReservation(@PathVariable Long id, @Valid @RequestBody ReservationRequestDTO requestDTO) {
        return ResponseEntity.ok(service.updateReservation(id, requestDTO));
    }

    @PatchMapping("/{id}/annuler")
    @PreAuthorize("@ownership.ownsReservation(#p0)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Annuler une reservation")
    public ResponseEntity<Void> annulerReservation(@PathVariable Long id) {
        service.annulerReservation(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ownership.ownsReservation(#p0)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une reservation")
    public ResponseEntity<Void> deleteReservation(@PathVariable Long id) {
        service.deleteReservation(id);
        return ResponseEntity.noContent().build();
    }
}
