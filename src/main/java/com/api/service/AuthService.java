package com.api.service;

import com.api.dto.AuthResponseDTO;
import com.api.entity.Conducteur;
import com.api.entity.Passager;
import com.api.entity.Utilisateur;
import com.api.enums.Role;
import com.api.exception.BusinessException;
import com.api.repository.ConducteurRepository;
import com.api.repository.PassagerRepository;
import com.api.repository.UtilisateurRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UtilisateurRepository utilisateurRepository;
    private final ConducteurRepository conducteurRepository;
    private final PassagerRepository passagerRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            UtilisateurRepository utilisateurRepository,
            ConducteurRepository conducteurRepository,
            PassagerRepository passagerRepository,
            PasswordEncoder passwordEncoder) {
        this.utilisateurRepository = utilisateurRepository;
        this.conducteurRepository = conducteurRepository;
        this.passagerRepository = passagerRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AuthResponseDTO registerConducteur(RegisterRequestDTO request) {
        if (utilisateurRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("Email is already in use: " + request.getEmail());
        }

        Utilisateur utilisateur = new Utilisateur(
                request.getEmail(),
                passwordEncoder.encode(request.getPassword()),
                Role.CONDUCTEUR
        );
        Utilisateur savedUser = utilisateurRepository.save(utilisateur);

        Conducteur conducteur = new Conducteur();
        conducteur.setNom(request.getNom());
        conducteur.setPrenom(request.getPrenom());
        conducteur.setUtilisateur(savedUser);
        Conducteur savedConducteur = conducteurRepository.save(conducteur);

        return new AuthResponseDTO(
                savedConducteur.getId(),
                savedConducteur.getNom(),
                savedConducteur.getPrenom(),
                savedUser.getEmail(),
                savedUser.getRole()
        );
    }

    @Transactional
    public AuthResponseDTO registerPassager(RegisterRequestDTO request) {
        if (utilisateurRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("Email is already in use: " + request.getEmail());
        }

        Utilisateur utilisateur = new Utilisateur(
                request.getEmail(),
                passwordEncoder.encode(request.getPassword()),
                Role.PASSAGER
        );
        Utilisateur savedUser = utilisateurRepository.save(utilisateur);

        Passager passager = new Passager();
        passager.setNom(request.getNom());
        passager.setPrenom(request.getPrenom());
        passager.setUtilisateur(savedUser);
        Passager savedPassager = passagerRepository.save(passager);

        return new AuthResponseDTO(
                savedPassager.getId(),
                savedPassager.getNom(),
                savedPassager.getPrenom(),
                savedUser.getEmail(),
                savedUser.getRole()
        );
    }
}