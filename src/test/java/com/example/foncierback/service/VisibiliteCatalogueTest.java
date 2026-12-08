package com.example.foncierback.service;

import com.example.foncierback.common.exception.ResourceNotFoundException;
import com.example.foncierback.entity.ModelMaison;
import com.example.foncierback.entity.ProgrammeFoncier;
import com.example.foncierback.entity.SocietePromotrice;
import com.example.foncierback.entity.enums.StatutAgrement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.example.foncierback.support.Connexion.acquereur;
import static com.example.foncierback.support.Connexion.admin;
import static com.example.foncierback.support.Connexion.agent;
import static com.example.foncierback.support.Connexion.anonyme;
import static com.example.foncierback.support.Connexion.en;
import static com.example.foncierback.support.Connexion.societe;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VisibiliteCatalogueTest {

    private final VisibiliteCatalogue visibilite = new VisibiliteCatalogue();
    private final SocietePromotrice agreee = societe(1, StatutAgrement.VERIFIER);
    private final SocietePromotrice enAttente = societe(2, StatutAgrement.EN_ATTENTE);
    private final SocietePromotrice refusee = societe(3, StatutAgrement.REFUSER);

    @AfterEach
    void deconnecter() {
        anonyme();
    }

    @Test
    void unVisiteurNeVoitQueLesSocietesAgreees() {
        anonyme();
        assertTrue(visibilite.estVisible(agreee));
        assertFalse(visibilite.estVisible(enAttente));
        assertFalse(visibilite.estVisible(refusee));
        assertFalse(visibilite.estVisible((SocietePromotrice) null));
    }

    @Test
    void unAcquereurNeVoitQueLesSocietesAgreees() {
        en(acquereur(10));
        assertTrue(visibilite.estVisible(agreee));
        assertFalse(visibilite.estVisible(enAttente));
    }

    @Test
    void unAgentVoitSonPropreCatalogueMemeSansAgrement() {
        en(agent(20, enAttente, true));
        assertTrue(visibilite.estVisible(enAttente));
        assertFalse(visibilite.estVisible(refusee));
    }

    @Test
    void lAdministrateurVoitTout() {
        en(admin(30));
        assertTrue(visibilite.estVisible(enAttente));
        assertTrue(visibilite.estVisible(programme(refusee)));
    }

    @Test
    void unProgrammeSansSocieteNestPasPublie() {
        anonyme();
        assertFalse(visibilite.estVisible(programme(null)));
    }

    @Test
    void lesModelesCommunsSontVisiblesDeTous() {
        anonyme();
        ModelMaison commun = new ModelMaison();
        ModelMaison prive = new ModelMaison();
        prive.setSocietePromotrice(enAttente);
        assertTrue(visibilite.estVisible(commun));
        assertFalse(visibilite.estVisible(prive));
    }

    @Test
    void unElementMasqueEstSignaleIntrouvable() {
        anonyme();
        assertThrows(ResourceNotFoundException.class, () -> visibilite.exigerVisible(programme(enAttente), 5L));
        assertEquals(agreee, visibilite.exigerVisible(agreee, 1L));
    }

    @Test
    void filtrerRetireLesElementsNonPublies() {
        anonyme();
        List<ProgrammeFoncier> programmes = List.of(programme(agreee), programme(enAttente), programme(null));
        assertEquals(1, visibilite.filtrer(programmes, ProgrammeFoncier::getSocietePromotrice).size());
        en(admin(30));
        assertEquals(3, visibilite.filtrer(programmes, ProgrammeFoncier::getSocietePromotrice).size());
    }

    private static ProgrammeFoncier programme(SocietePromotrice societe) {
        ProgrammeFoncier programme = new ProgrammeFoncier();
        programme.setSocietePromotrice(societe);
        return programme;
    }
}
