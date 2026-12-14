package com.api.security;

import com.api.repository.ConducteurRepository;
import com.api.repository.PassagerRepository;
import com.api.repository.PointArretRepository;
import com.api.repository.ReservationRepository;
import com.api.repository.TrajetRepository;
import com.api.repository.VehiculeRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service("ownership")
public class OwnershipAuthorizationService {

    private final ConducteurRepository conducteurRepository;
    private final PassagerRepository passagerRepository;
    private final VehiculeRepository vehiculeRepository;
    private final TrajetRepository trajetRepository;
    private final ReservationRepository reservationRepository;
    private final PointArretRepository pointArretRepository;

    public OwnershipAuthorizationService(ConducteurRepository conducteurRepository,
                                         PassagerRepository passagerRepository,
                                         VehiculeRepository vehiculeRepository,
                                         TrajetRepository trajetRepository,
                                         ReservationRepository reservationRepository,
                                         PointArretRepository pointArretRepository) {
        this.conducteurRepository = conducteurRepository;
        this.passagerRepository = passagerRepository;
        this.vehiculeRepository = vehiculeRepository;
        this.trajetRepository = trajetRepository;
        this.reservationRepository = reservationRepository;
        this.pointArretRepository = pointArretRepository;
    }

    public boolean ownsConducteur(Long conducteurId) {
        // Roles say what a user can do; these checks make sure they do it to their own data.
        Long userId = currentUserId();
        return userId != null && conducteurRepository.existsByIdAndUtilisateur_Id(conducteurId, userId);
    }

    public boolean ownsPassager(Long passagerId) {
        Long userId = currentUserId();
        return userId != null && passagerRepository.existsByIdAndUtilisateur_Id(passagerId, userId);
    }

    public boolean ownsVehicule(Long vehiculeId) {
        Long userId = currentUserId();
        return userId != null && vehiculeRepository.existsByIdAndConducteur_Utilisateur_Id(vehiculeId, userId);
    }

    public boolean ownsTrajet(Long trajetId) {
        Long userId = currentUserId();
        return userId != null && trajetRepository.existsByIdAndConducteur_Utilisateur_Id(trajetId, userId);
    }

    public boolean canReadReservation(Long reservationId) {
        Long userId = currentUserId();
        return userId != null && (isConducteur()
                ? reservationRepository.existsByIdAndTrajet_Conducteur_Utilisateur_Id(reservationId, userId)
                : reservationRepository.existsByIdAndPassager_Utilisateur_Id(reservationId, userId));
    }

    public boolean ownsReservation(Long reservationId) {
        Long userId = currentUserId();
        return userId != null && reservationRepository.existsByIdAndPassager_Utilisateur_Id(reservationId, userId);
    }

    public boolean ownsPointArret(Long pointArretId) {
        Long userId = currentUserId();
        return userId != null && pointArretRepository.existsByIdAndTrajet_Conducteur_Utilisateur_Id(pointArretId, userId);
    }

    public boolean isConducteur() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_CONDUCTEUR".equals(authority.getAuthority()));
    }

    public Long currentUserId() {
        return CurrentUserId.getOrNull();
    }
}
