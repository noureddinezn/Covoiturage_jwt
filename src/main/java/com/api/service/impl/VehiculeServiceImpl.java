package com.api.service.impl;

import com.api.dto.request.VehiculeRequestDTO;
import com.api.dto.response.VehiculeResponseDTO;
import com.api.entity.Conducteur;
import com.api.entity.Vehicule;
import com.api.exception.BusinessException;
import com.api.exception.ResourceNotFoundException;
import com.api.mapper.VehiculeMapper;
import com.api.repository.ConducteurRepository;
import com.api.repository.VehiculeRepository;
import com.api.security.CurrentUserId;
import com.api.service.VehiculeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VehiculeServiceImpl implements VehiculeService {

    private final VehiculeRepository vehiculeRepository;
    private final ConducteurRepository conducteurRepository;
    private final VehiculeMapper mapper;

    @Override
    @Transactional
    @PreAuthorize("hasRole('CONDUCTEUR') and @ownership.ownsConducteur(#p0.conducteurId)")
    public VehiculeResponseDTO saveVehicule(VehiculeRequestDTO requestDTO) {
        if (vehiculeRepository.existsByImmatriculation(requestDTO.getImmatriculation())) {
            throw new BusinessException("registration_already_used", "L'immatriculation est deja utilisee.");
        }

        Conducteur conducteur = conducteurRepository.findById(requestDTO.getConducteurId())
                .orElseThrow(() -> new ResourceNotFoundException("Conducteur introuvable avec l'ID : " + requestDTO.getConducteurId()));

        Vehicule vehicule = mapper.toEntity(requestDTO);
        vehicule.setConducteur(conducteur);

        Vehicule savedVehicule = vehiculeRepository.save(vehicule);
        return mapper.toResponseDTO(savedVehicule);
    }

    @Override
    @PreAuthorize("hasRole('CONDUCTEUR') and @ownership.ownsVehicule(#p0)")
    public VehiculeResponseDTO getVehiculeById(Long id) {
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicule introuvable avec l'ID : " + id));
        return mapper.toResponseDTO(vehicule);
    }

    @Override
    @PreAuthorize("hasRole('CONDUCTEUR')")
    public List<VehiculeResponseDTO> getAllVehicules() {
        Long userId = CurrentUserId.getOrNull();
        if (userId == null) {
            return List.of();
        }
        return vehiculeRepository.findAllByConducteur_Utilisateur_Id(userId).stream()
                .map(mapper::toResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    @PreAuthorize("hasRole('CONDUCTEUR') and @ownership.ownsVehicule(#p0) and @ownership.ownsConducteur(#p1.conducteurId)")
    public VehiculeResponseDTO updateVehicule(Long id, VehiculeRequestDTO requestDTO) {
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicule introuvable avec l'ID : " + id));

        if (!vehicule.getImmatriculation().equals(requestDTO.getImmatriculation()) &&
                vehiculeRepository.existsByImmatriculation(requestDTO.getImmatriculation())) {
            throw new BusinessException("registration_already_used", "L'immatriculation est deja utilisee.");
        }

        Conducteur conducteur = conducteurRepository.findById(requestDTO.getConducteurId())
                .orElseThrow(() -> new ResourceNotFoundException("Conducteur introuvable avec l'ID : " + requestDTO.getConducteurId()));

        vehicule.setMarque(requestDTO.getMarque());
        vehicule.setModele(requestDTO.getModele());
        vehicule.setImmatriculation(requestDTO.getImmatriculation());
        vehicule.setCouleur(requestDTO.getCouleur());
        vehicule.setCapacite(requestDTO.getCapacite());
        vehicule.setConducteur(conducteur);

        Vehicule updatedVehicule = vehiculeRepository.save(vehicule);
        return mapper.toResponseDTO(updatedVehicule);
    }

    @Override
    @Transactional
    @PreAuthorize("hasRole('CONDUCTEUR') and @ownership.ownsVehicule(#p0)")
    public void deleteVehicule(Long id) {
        if (!vehiculeRepository.existsById(id)) {
            throw new ResourceNotFoundException("Vehicule introuvable avec l'ID : " + id);
        }
        vehiculeRepository.deleteById(id);
    }
}