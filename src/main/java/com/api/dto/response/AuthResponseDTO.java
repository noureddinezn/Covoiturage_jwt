package com.api.dto;

import com.api.enums.Role;

public class AuthResponseDTO {

    private Long id;
    private String nom;
    private String prenom;
    private String email;
    private Role role;

    public AuthResponseDTO(Long id, String nom, String prenom, String email, Role role) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.email = email;
        this.role = role;
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public String getEmail() { return email; }
    public Role getRole() { return role; }
}