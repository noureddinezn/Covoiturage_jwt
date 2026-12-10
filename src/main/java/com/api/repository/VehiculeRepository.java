package com.api.repository;

import com.api.entity.Vehicule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VehiculeRepository extends JpaRepository<Vehicule, Long> {
    boolean existsByImmatriculation(String immatriculation);
    boolean existsByIdAndConducteur_Utilisateur_Id(Long id, Long utilisateurId);
    List<Vehicule> findAllByConducteur_Utilisateur_Id(Long utilisateurId);
}