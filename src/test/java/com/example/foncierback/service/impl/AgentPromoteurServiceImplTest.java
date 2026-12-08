package com.example.foncierback.service.impl;

import com.example.foncierback.dto.request.AgentPromoteurRequest;
import com.example.foncierback.entity.AgentPromoteur;
import com.example.foncierback.entity.SocietePromotrice;
import com.example.foncierback.entity.enums.StatutAgrement;
import com.example.foncierback.entity.enums.StatutCompte;
import com.example.foncierback.repository.AgentPromoteurRepository;
import com.example.foncierback.repository.RendezVousRepository;
import com.example.foncierback.repository.ReservationRepository;
import com.example.foncierback.repository.SocietePromotriceRepository;
import com.example.foncierback.repository.TypeFonctionRepository;
import com.example.foncierback.repository.UtilisateurRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static com.example.foncierback.support.Connexion.admin;
import static com.example.foncierback.support.Connexion.agent;
import static com.example.foncierback.support.Connexion.anonyme;
import static com.example.foncierback.support.Connexion.en;
import static com.example.foncierback.support.Connexion.societe;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Un agent qui modifie son propre profil ne change ni de société, ni de rôle, ni de statut. */
class AgentPromoteurServiceImplTest {

    private final AgentPromoteurRepository agents = mock(AgentPromoteurRepository.class);
    private final SocietePromotriceRepository societes = mock(SocietePromotriceRepository.class);
    private AgentPromoteurServiceImpl service;

    private final SocietePromotrice societeA = societe(1, StatutAgrement.VERIFIER);
    private final SocietePromotrice societeB = societe(2, StatutAgrement.VERIFIER);
    private AgentPromoteur collaborateur;

    @BeforeEach
    void preparer() {
        service = new AgentPromoteurServiceImpl(agents, mock(UtilisateurRepository.class), societes,
                mock(TypeFonctionRepository.class), mock(PasswordEncoder.class),
                mock(ReservationRepository.class), mock(RendezVousRepository.class));
        collaborateur = agent(101, societeA, false);
        collaborateur.setTelephone("+22376000001");
        collaborateur.setStatut(StatutCompte.SUSPENDU);
        when(agents.findById(101L)).thenReturn(Optional.of(collaborateur));
        when(agents.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(societes.findById(2L)).thenReturn(Optional.of(societeB));
    }

    @AfterEach
    void deconnecter() {
        anonyme();
    }

    @Test
    void unCollaborateurNePeutPasSAutoPromouvoir() {
        en(collaborateur);
        service.update(101L, demandeEscalade());

        assertFalse(collaborateur.isEstResponsableSociete());
        assertEquals(societeA, collaborateur.getSocietePromotrice());
        assertEquals(StatutCompte.SUSPENDU, collaborateur.getStatut());
    }

    @Test
    void lAdministrateurPeutReaffecterUnAgent() {
        en(admin(1));
        service.update(101L, demandeEscalade());

        assertTrue(collaborateur.isEstResponsableSociete());
        assertEquals(societeB, collaborateur.getSocietePromotrice());
        assertEquals(StatutCompte.ACTIF, collaborateur.getStatut());
    }

    private static AgentPromoteurRequest demandeEscalade() {
        AgentPromoteurRequest request = new AgentPromoteurRequest();
        request.setNom("Traoré");
        request.setPrenom("Awa");
        request.setTelephone("+22376000001");
        request.setEstResponsableSociete(true);
        request.setSocieteId(2L);
        request.setStatut(StatutCompte.ACTIF);
        return request;
    }
}
