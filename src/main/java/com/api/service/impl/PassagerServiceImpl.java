package com.api.service.impl;

import com.api.dto.request.PassagerRequestDTO;
import com.api.dto.response.ProfilResumeDTO;
import com.api.dto.response.PassagerResponseDTO;
import com.api.entity.Passager;
import com.api.exception.BusinessException;
import com.api.exception.ResourceNotFoundException;
import com.api.mapper.PassagerMapper;
import com.api.repository.PassagerRepository;
import com.api.repository.UtilisateurRepository;
import com.api.security.CurrentUserId;
import com.api.service.PassagerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class PassagerServiceImpl implements PassagerService {

    private final PassagerRepository repository;
    private final PassagerMapper mapper;
    private final UtilisateurRepository utilisateurRepository;

    @Override
    @Transactional
    public PassagerResponseDTO savePassager(PassagerRequestDTO requestDTO) {
        if (repository.existsByEmail(requestDTO.getEmail())) {
            throw new BusinessException("email_already_used", "L'email est deja utilise.");
        }

        Passager passager = mapper.toEntity(requestDTO);
        Long userId = CurrentUserId.getOrNull();
        if (userId != null) {
            if (repository.existsByUtilisateur_Id(userId)) {
                throw new BusinessException("profile_already_exists", "Un profil passager existe deja pour cet utilisateur.");
            }
            passager.setUtilisateur(utilisateurRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable.")));
        }
        Passager savedPassager = repository.save(passager);
        return mapper.toResponseDTO(savedPassager);
    }

    @Override
    public PassagerResponseDTO getPassagerById(Long id) {
        Passager passager = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Passager introuvable avec l'ID : " + id));
        return mapper.toResponseDTO(passager);
    }

    @Override
    public List<ProfilResumeDTO> rechercherPassagers(String recherche) {
        String terme = recherche.strip().toLowerCase(Locale.ROOT);
        return repository.findAll().stream()
                .map(profil -> new ProfilResumeDTO(profil.getId(), profil.getNom(), profil.getPrenom()))
                .filter(profil -> profil.correspondAuNom(terme))
                .toList();
    }

    @Override
    @Transactional
    public PassagerResponseDTO updatePassager(Long id, PassagerRequestDTO requestDTO) {
        Passager passager = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Passager introuvable avec l'ID : " + id));

        if (!passager.getEmail().equals(requestDTO.getEmail()) && repository.existsByEmail(requestDTO.getEmail())) {
            throw new BusinessException("email_already_used", "L'email est deja utilise.");
        }

        passager.setNom(requestDTO.getNom());
        passager.setPrenom(requestDTO.getPrenom());
        passager.setEmail(requestDTO.getEmail());
        passager.setTelephone(requestDTO.getTelephone());

        Passager updatedPassager = repository.save(passager);
        return mapper.toResponseDTO(updatedPassager);
    }

    @Override
    @Transactional
    public void deletePassager(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Passager introuvable avec l'ID : " + id);
        }
        repository.deleteById(id);
    }
}