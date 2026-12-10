package com.api.repository;

import com.api.entity.Reservation;
import com.api.enums.StatutReservation;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.api.entity.Passager;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    boolean existsByPassagerIdAndTrajetIdAndStatut(Long passagerId, Long trajetId, StatutReservation statut);
    boolean existsByIdAndPassager_Utilisateur_Id(Long id, Long utilisateurId);
    boolean existsByIdAndTrajet_Conducteur_Utilisateur_Id(Long id, Long utilisateurId);
    List<Reservation> findAllByPassager_Utilisateur_IdOrTrajet_Conducteur_Utilisateur_Id(
            Long passagerUtilisateurId, Long conducteurUtilisateurId);

}
