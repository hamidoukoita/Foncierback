package com.example.foncierback.support;

import com.example.foncierback.config.security.CustomUserDetails;
import com.example.foncierback.entity.Acquereur;
import com.example.foncierback.entity.Administrateur;
import com.example.foncierback.entity.AgentPromoteur;
import com.example.foncierback.entity.SocietePromotrice;
import com.example.foncierback.entity.Utilisateur;
import com.example.foncierback.entity.enums.StatutAgrement;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** Fabrique d'utilisateurs connectés pour les tests unitaires de sécurité. */
public final class Connexion {

    private Connexion() {
    }

    public static SocietePromotrice societe(long id, StatutAgrement statut) {
        SocietePromotrice societe = new SocietePromotrice();
        societe.setId(id);
        societe.setNom("Société " + id);
        societe.setStatutAgrement(statut);
        return societe;
    }

    public static AgentPromoteur agent(long id, SocietePromotrice societe, boolean responsable) {
        AgentPromoteur agent = new AgentPromoteur();
        agent.setId(id);
        agent.setSocietePromotrice(societe);
        agent.setEstResponsableSociete(responsable);
        return agent;
    }

    public static Acquereur acquereur(long id) {
        Acquereur acquereur = new Acquereur();
        acquereur.setId(id);
        return acquereur;
    }

    public static Administrateur admin(long id) {
        Administrateur admin = new Administrateur();
        admin.setId(id);
        return admin;
    }

    public static void en(Utilisateur utilisateur) {
        CustomUserDetails details = new CustomUserDetails(utilisateur);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
    }

    public static void anonyme() {
        SecurityContextHolder.clearContext();
    }
}
