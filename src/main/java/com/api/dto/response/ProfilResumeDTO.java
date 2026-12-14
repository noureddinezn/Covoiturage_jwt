package com.api.dto.response;

import java.util.Locale;

public record ProfilResumeDTO(Long id, String nom, String prenom) {
    public boolean correspondAuNom(String terme) {
        return (prenom + " " + nom).toLowerCase(Locale.ROOT).contains(terme)
                || (nom + " " + prenom).toLowerCase(Locale.ROOT).contains(terme);
    }
}
