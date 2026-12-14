package com.api.service.impl;

import com.api.dto.request.ConducteurRequestDTO;
import com.api.dto.response.ProfilResumeDTO;
import com.api.dto.response.ConducteurResponseDTO;
import com.api.entity.Conducteur;
import com.api.exception.BusinessException;
import com.api.exception.ResourceNotFoundException;
import com.api.mapper.ConducteurMapper;
import com.api.repository.ConducteurRepository;
import com.api.repository.UtilisateurRepository;
import com.api.security.CurrentUserId;
import com.api.service.ConducteurService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ConducteurServiceImpl implements ConducteurService {

    private final ConducteurRepository repository;
    private final ConducteurMapper mapper;
    private final UtilisateurRepository utilisateurRepository;

    @Override
    @Transactional
    public ConducteurResponseDTO saveConducteur(ConducteurRequestDTO requestDTO) {
        if (repository.existsByEmail(requestDTO.getEmail())) {
            throw new BusinessException("email_already_used", "L'email est deja utilise.");
        }
        if (repository.existsByNumeroPermis(requestDTO.getNumeroPermis())) {
            throw new BusinessException("license_already_used", "Le numero de permis est deja utilise.");
        }

        if (repository.existsByTelephone(requestDTO.getTelephone())) {
            throw new BusinessException("phone_already_used", "Le telephone est deja utilise.");
        }

        Conducteur conducteur = mapper.toEntity(requestDTO);
        Long userId = CurrentUserId.getOrNull();
        if (userId != null) {
            if (repository.existsByUtilisateur_Id(userId)) {
                throw new BusinessException("profile_already_exists", "Un profil conducteur existe deja pour cet utilisateur.");
            }
            conducteur.setUtilisateur(utilisateurRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable.")));
        }
        Conducteur savedConducteur = repository.save(conducteur);

        return mapper.toResponseDTO(savedConducteur);
    }

    @Override
    public ConducteurResponseDTO getConducteurById(Long id) {
        Conducteur conducteur = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conducteur introuvable avec l'ID : " + id));
        return mapper.toResponseDTO(conducteur);
    }

    @Override
    public List<ProfilResumeDTO> rechercherConducteurs(String recherche) {
        String terme = recherche.strip().toLowerCase(Locale.ROOT);
        return repository.findAll().stream()
                .map(profil -> new ProfilResumeDTO(profil.getId(), profil.getNom(), profil.getPrenom()))
                .filter(profil -> profil.correspondAuNom(terme))
                .toList();
    }
    @Override
    @Transactional
    public ConducteurResponseDTO updateConducteur(Long id, ConducteurRequestDTO requestDTO) {
        Conducteur conducteur = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conducteur introuvable avec l'ID : " + id));

        if (!conducteur.getEmail().equals(requestDTO.getEmail()) && repository.existsByEmail(requestDTO.getEmail())) {
            throw new BusinessException("email_already_used", "L'email est deja utilise.");
        }
        if (!conducteur.getNumeroPermis().equals(requestDTO.getNumeroPermis()) && repository.existsByNumeroPermis(requestDTO.getNumeroPermis())) {
            throw new BusinessException("license_already_used", "Le numero de permis est deja utilise.");
        }

        if (!conducteur.getTelephone().equals(requestDTO.getTelephone())
                && repository.existsByTelephone(requestDTO.getTelephone())) {
            throw new BusinessException("phone_already_used", "Le telephone est deja utilise.");
        }

        conducteur.setNom(requestDTO.getNom());
        conducteur.setPrenom(requestDTO.getPrenom());
        conducteur.setEmail(requestDTO.getEmail());
        conducteur.setTelephone(requestDTO.getTelephone());
        conducteur.setNumeroPermis(requestDTO.getNumeroPermis());

        Conducteur updatedConducteur = repository.save(conducteur);
        return mapper.toResponseDTO(updatedConducteur);
    }

    @Override
    @Transactional
    public void deleteConducteur(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Conducteur introuvable avec l'ID : " + id);
        }
        repository.deleteById(id);
    }


}