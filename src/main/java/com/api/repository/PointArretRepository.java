package com.api.repository;

import com.api.entity.PointArret;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PointArretRepository extends JpaRepository<PointArret, Long> {
    boolean existsByIdAndTrajet_Conducteur_Utilisateur_Id(Long id, Long utilisateurId);

    List<PointArret> findAllByTrajet_Conducteur_Utilisateur_Id(Long utilisateurId);

    List<PointArret> findByTrajetIdOrderByOrdreAsc(Long trajetId);
}