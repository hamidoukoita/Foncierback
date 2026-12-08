package com.example.foncierback.config.security;

import com.example.foncierback.entity.Acquereur;
import com.example.foncierback.entity.AgentPromoteur;
import com.example.foncierback.entity.Creneau;
import com.example.foncierback.entity.Notification;
import com.example.foncierback.entity.ParcelleIndividuelle;
import com.example.foncierback.entity.ProgrammeFoncier;
import com.example.foncierback.entity.RendezVous;
import com.example.foncierback.entity.Reservation;
import com.example.foncierback.entity.SocietePromotrice;
import com.example.foncierback.entity.enums.StatutAgrement;
import com.example.foncierback.repository.AgentPromoteurRepository;
import com.example.foncierback.repository.BienFoncierRepository;
import com.example.foncierback.repository.CommoditerRepository;
import com.example.foncierback.repository.CreneauRepository;
import com.example.foncierback.repository.DocumentKycRepository;
import com.example.foncierback.repository.LienPanoramaRepository;
import com.example.foncierback.repository.MediaFoncierRepository;
import com.example.foncierback.repository.ModelMaisonRepository;
import com.example.foncierback.repository.NotificationRepository;
import com.example.foncierback.repository.PlanMasseElementRepository;
import com.example.foncierback.repository.PlanMasseRepository;
import com.example.foncierback.repository.ProgrammeFoncierRepository;
import com.example.foncierback.repository.ProjetConstructionRepository;
import com.example.foncierback.repository.PropositionProjetRepository;
import com.example.foncierback.repository.ProximiteCommoditeRepository;
import com.example.foncierback.repository.RendezVousRepository;
import com.example.foncierback.repository.ReservationRepository;
import com.example.foncierback.service.ProjetConstructionAcces;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static com.example.foncierback.support.Connexion.acquereur;
import static com.example.foncierback.support.Connexion.admin;
import static com.example.foncierback.support.Connexion.agent;
import static com.example.foncierback.support.Connexion.anonyme;
import static com.example.foncierback.support.Connexion.en;
import static com.example.foncierback.support.Connexion.societe;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ControleAccesTest {

    private final ProgrammeFoncierRepository programmes = mock(ProgrammeFoncierRepository.class);
    private final BienFoncierRepository biens = mock(BienFoncierRepository.class);
    private final ReservationRepository reservations = mock(ReservationRepository.class);
    private final RendezVousRepository rendezVous = mock(RendezVousRepository.class);
    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final AgentPromoteurRepository agents = mock(AgentPromoteurRepository.class);

    private ControleAcces acces;

    private final SocietePromotrice societeA = societe(1, StatutAgrement.VERIFIER);
    private final SocietePromotrice societeB = societe(2, StatutAgrement.VERIFIER);
    private final AgentPromoteur responsableA = agent(100, societeA, true);
    private final AgentPromoteur collaborateurA = agent(101, societeA, false);
    private final AgentPromoteur autreCollaborateurA = agent(102, societeA, false);
    private final AgentPromoteur responsableB = agent(200, societeB, true);
    private final Acquereur acquereur = acquereur(300);
    private final Acquereur autreAcquereur = acquereur(301);

    @BeforeEach
    void preparer() {
        acces = new ControleAcces(programmes, biens, mock(PlanMasseRepository.class),
                mock(PlanMasseElementRepository.class), mock(MediaFoncierRepository.class),
                mock(LienPanoramaRepository.class), mock(ModelMaisonRepository.class), mock(CreneauRepository.class),
                mock(CommoditerRepository.class), mock(ProximiteCommoditeRepository.class), reservations, rendezVous,
                mock(ProjetConstructionRepository.class), mock(PropositionProjetRepository.class), notifications,
                agents, mock(DocumentKycRepository.class), new ProjetConstructionAcces());

        ProgrammeFoncier programmeA = new ProgrammeFoncier();
        programmeA.setId(10L);
        programmeA.setSocietePromotrice(societeA);
        when(programmes.findById(10L)).thenReturn(Optional.of(programmeA));
        when(programmes.findById(99L)).thenReturn(Optional.empty());

        ParcelleIndividuelle parcelleA = new ParcelleIndividuelle();
        parcelleA.setId(20L);
        parcelleA.setSocietePromotrice(societeA);
        when(biens.findById(20L)).thenReturn(Optional.of(parcelleA));

        Reservation reservation = new Reservation();
        reservation.setId(30L);
        reservation.setAcquereur(acquereur);
        reservation.setAgentPromoteur(collaborateurA);
        reservation.setBienFoncier(parcelleA);
        when(reservations.findById(30L)).thenReturn(Optional.of(reservation));

        // Rendez-vous au siège : pas de bien, la société vient du créneau.
        Creneau creneau = new Creneau();
        creneau.setSocietePromotrice(societeA);
        RendezVous rdv = new RendezVous();
        rdv.setId(40L);
        rdv.setAcquereur(acquereur);
        rdv.setCreneau(creneau);
        when(rendezVous.findById(40L)).thenReturn(Optional.of(rdv));

        Notification notification = new Notification();
        notification.setId(50L);
        notification.setUtilisateur(acquereur);
        when(notifications.findById(50L)).thenReturn(Optional.of(notification));

        when(agents.findById(anyLong())).thenReturn(Optional.empty());
        when(agents.findById(101L)).thenReturn(Optional.of(collaborateurA));
    }

    @AfterEach
    void deconnecter() {
        anonyme();
    }

    // ------------------------------------------------------------------ Catalogue

    @Test
    void seulLeResponsableDeLaSocieteGereSonProgramme() {
        en(responsableA);
        assertTrue(acces.gereProgramme(10L));
        assertTrue(acces.gereSociete(1L));
        assertFalse(acces.gereSociete(2L));
        assertFalse(acces.gereSociete(null));

        en(responsableB);
        assertFalse(acces.gereProgramme(10L));
        assertFalse(acces.gereBien(20L));
    }

    @Test
    void unCollaborateurOuUnAcquereurNeModifiePasLeCatalogue() {
        en(collaborateurA);
        assertFalse(acces.gereProgramme(10L));
        assertFalse(acces.gereBien(20L));

        en(acquereur);
        assertFalse(acces.gereProgramme(10L));
        assertFalse(acces.gereProgramme(99L));
        assertFalse(acces.gereSociete(1L));
    }

    @Test
    void lAdministrateurGereTout() {
        en(admin(1));
        assertTrue(acces.gereProgramme(10L));
        assertTrue(acces.gereSociete(null));
    }

    @Test
    void unResponsableAtteintLe404PourUnProgrammeInexistant() {
        en(responsableA);
        assertTrue(acces.gereProgramme(99L));
    }

    // ------------------------------------------------------------------ Réservations

    @Test
    void uneReservationNestVueQueParSesAyantsDroit() {
        en(acquereur);
        assertTrue(acces.voitReservation(30L));
        assertTrue(acces.possedeReservation(30L));
        assertFalse(acces.suitReservation(30L));

        en(autreAcquereur);
        assertFalse(acces.voitReservation(30L));
        assertFalse(acces.possedeReservation(30L));

        en(collaborateurA);
        assertTrue(acces.voitReservation(30L));
        assertTrue(acces.suitReservation(30L));
        assertFalse(acces.attribueReservation(30L));
        assertFalse(acces.possedeReservation(30L));

        en(autreCollaborateurA);
        assertFalse(acces.voitReservation(30L));
        assertFalse(acces.suitReservation(30L));

        en(responsableA);
        assertTrue(acces.voitReservation(30L));
        assertTrue(acces.attribueReservation(30L));

        en(responsableB);
        assertFalse(acces.voitReservation(30L));
        assertFalse(acces.attribueReservation(30L));
    }

    // ------------------------------------------------------------------ Rendez-vous

    @Test
    void unRendezVousAuSiegeSuitLaSocieteDuCreneau() {
        en(responsableA);
        assertTrue(acces.voitRendezVous(40L));
        assertTrue(acces.attribueRendezVous(40L));

        en(responsableB);
        assertFalse(acces.voitRendezVous(40L));
        assertFalse(acces.suitRendezVous(40L));

        en(autreAcquereur);
        assertFalse(acces.voitRendezVous(40L));
        assertFalse(acces.possedeRendezVous(40L));

        en(acquereur);
        assertTrue(acces.possedeRendezVous(40L));
    }

    // ------------------------------------------------------------------ Comptes

    @Test
    void seulLeResponsableDeSaSocieteGereUnAgent() {
        en(responsableA);
        assertTrue(acces.gereAgent(101L));
        en(responsableB);
        assertFalse(acces.gereAgent(101L));
        assertFalse(acces.voitAgent(101L));
        en(collaborateurA);
        assertTrue(acces.voitAgent(101L));
        assertFalse(acces.gereAgent(101L));
    }

    @Test
    void uneNotificationNestLueQueParSonDestinataire() {
        en(acquereur);
        assertTrue(acces.possedeNotification(50L));
        en(autreAcquereur);
        assertFalse(acces.possedeNotification(50L));
    }
}
