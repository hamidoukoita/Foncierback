package com.example.foncierback.config.security;

import com.example.foncierback.entity.AgentPromoteur;
import com.example.foncierback.entity.BienFoncier;
import com.example.foncierback.entity.MediaFoncier;
import com.example.foncierback.entity.RendezVous;
import com.example.foncierback.entity.SocietePromotrice;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Contrôles de propriété appelés depuis les {@code @PreAuthorize} des controllers : {@code @acces.gereProgramme(#id)}.
 * <p>
 * Règles :
 * <ul>
 *   <li><b>gere…</b> : catalogue d'une société (programmes, biens, plans, médias…) — l'administrateur
 *       ou le responsable de la société propriétaire ;</li>
 *   <li><b>voit… / suit… / attribue… / possede…</b> : dossiers (réservations, visites, projets) — l'acquéreur
 *       titulaire, l'agent chargé, le responsable de la société concernée, l'administrateur.</li>
 * </ul>
 * Une ressource introuvable est laissée passer pour qui a le profil requis : le service répond alors 404.
 */
@Component("acces")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ControleAcces {

    private final ProgrammeFoncierRepository programmeRepository;
    private final BienFoncierRepository bienRepository;
    private final PlanMasseRepository planMasseRepository;
    private final PlanMasseElementRepository elementRepository;
    private final MediaFoncierRepository mediaRepository;
    private final LienPanoramaRepository lienRepository;
    private final ModelMaisonRepository modeleRepository;
    private final CreneauRepository creneauRepository;
    private final CommoditerRepository commoditeRepository;
    private final ProximiteCommoditeRepository proximiteRepository;
    private final ReservationRepository reservationRepository;
    private final RendezVousRepository rendezVousRepository;
    private final ProjetConstructionRepository projetRepository;
    private final PropositionProjetRepository propositionRepository;
    private final NotificationRepository notificationRepository;
    private final AgentPromoteurRepository agentRepository;
    private final DocumentKycRepository documentKycRepository;
    private final ProjetConstructionAcces projetAcces;

    // ------------------------------------------------------------------ Société

    /** Administrateur, ou responsable de cette société. */
    public boolean gereSociete(Long societeId) {
        if (SecurityUtils.isAdmin()) return true;
        return societeId != null
                && SecurityUtils.isResponsableSociete()
                && Objects.equals(societeId, SecurityUtils.getCurrentSocieteId());
    }

    // ------------------------------------------------------------------ Catalogue

    public boolean gereProgramme(Long programmeId) {
        return gere(programmeId, programmeRepository::findById, p -> p.getSocietePromotrice());
    }

    public boolean gereBien(Long bienId) {
        return gere(bienId, bienRepository::findById, BienFoncier::societeGestionnaire);
    }

    public boolean gerePlanMasse(Long planMasseId) {
        return gere(planMasseId, planMasseRepository::findById,
                plan -> plan.getProgrammeFoncier() != null ? plan.getProgrammeFoncier().getSocietePromotrice() : null);
    }

    public boolean gereElementPlan(Long elementId) {
        return gere(elementId, elementRepository::findById,
                e -> e.getPlanMasse() != null && e.getPlanMasse().getProgrammeFoncier() != null
                        ? e.getPlanMasse().getProgrammeFoncier().getSocietePromotrice() : null);
    }

    public boolean gereMedia(Long mediaId) {
        return gere(mediaId, mediaRepository::findById, ControleAcces::societeDuMedia);
    }

    public boolean gereLienPanorama(Long lienId) {
        return gere(lienId, lienRepository::findById, lien -> societeDuMedia(lien.getSource()));
    }

    /** Un modèle sans société appartient au catalogue commun : seul l'administrateur le modifie. */
    public boolean gereModele(Long modeleId) {
        return gere(modeleId, modeleRepository::findById, m -> m.getSocietePromotrice());
    }

    public boolean gereCreneau(Long creneauId) {
        return gere(creneauId, creneauRepository::findById, c -> c.getSocietePromotrice());
    }

    public boolean gereCommodite(Long commoditeId) {
        return gere(commoditeId, commoditeRepository::findById, c -> c.getSocietePromotrice());
    }

    public boolean gereProximite(Long proximiteId) {
        return gere(proximiteId, proximiteRepository::findById, p -> p.getProgrammeFoncier() != null
                ? p.getProgrammeFoncier().getSocietePromotrice()
                : p.getBienFoncier() != null ? p.getBienFoncier().societeGestionnaire() : null);
    }

    // ------------------------------------------------------------------ Réservations

    /** Acquéreur titulaire, agent chargé du dossier, responsable de la société du bien. */
    public boolean voitReservation(Long reservationId) {
        if (SecurityUtils.isAdmin()) return true;
        return reservationRepository.findById(reservationId)
                .map(r -> estUtilisateur(r.getAcquereur() != null ? r.getAcquereur().getId() : null)
                        || suit(r.getAgentPromoteur(), societeDuBien(r.getBienFoncier())))
                .orElse(true);
    }

    /** Agent chargé du dossier ou responsable de la société du bien. */
    public boolean suitReservation(Long reservationId) {
        if (SecurityUtils.isAdmin()) return true;
        return reservationRepository.findById(reservationId)
                .map(r -> suit(r.getAgentPromoteur(), societeDuBien(r.getBienFoncier())))
                .orElse(SecurityUtils.isAgent());
    }

    /** Responsable de la société du bien (attribution à un agent). */
    public boolean attribueReservation(Long reservationId) {
        if (SecurityUtils.isAdmin()) return true;
        return reservationRepository.findById(reservationId)
                .map(r -> estResponsableDe(societeDuBien(r.getBienFoncier())))
                .orElse(SecurityUtils.isResponsableSociete());
    }

    public boolean possedeReservation(Long reservationId) {
        if (SecurityUtils.isAdmin()) return true;
        return reservationRepository.findById(reservationId)
                .map(r -> estUtilisateur(r.getAcquereur() != null ? r.getAcquereur().getId() : null))
                .orElse(SecurityUtils.isAcquereur());
    }

    /** Agent de la société qui commercialise le bien. */
    public boolean membreSocieteDuBien(Long bienId) {
        if (SecurityUtils.isAdmin()) return true;
        return bienRepository.findById(bienId)
                .map(b -> estAgentDe(b.societeGestionnaire()))
                .orElse(SecurityUtils.isAgent());
    }

    // ------------------------------------------------------------------ Rendez-vous

    public boolean voitRendezVous(Long rendezVousId) {
        if (SecurityUtils.isAdmin()) return true;
        return rendezVousRepository.findById(rendezVousId)
                .map(rdv -> estUtilisateur(rdv.getAcquereur() != null ? rdv.getAcquereur().getId() : null)
                        || suit(rdv.getAgentPromoteur(), societeDuRendezVous(rdv)))
                .orElse(true);
    }

    public boolean suitRendezVous(Long rendezVousId) {
        if (SecurityUtils.isAdmin()) return true;
        return rendezVousRepository.findById(rendezVousId)
                .map(rdv -> suit(rdv.getAgentPromoteur(), societeDuRendezVous(rdv)))
                .orElse(SecurityUtils.isAgent());
    }

    public boolean attribueRendezVous(Long rendezVousId) {
        if (SecurityUtils.isAdmin()) return true;
        return rendezVousRepository.findById(rendezVousId)
                .map(rdv -> estResponsableDe(societeDuRendezVous(rdv)))
                .orElse(SecurityUtils.isResponsableSociete());
    }

    public boolean possedeRendezVous(Long rendezVousId) {
        if (SecurityUtils.isAdmin()) return true;
        return rendezVousRepository.findById(rendezVousId)
                .map(rdv -> estUtilisateur(rdv.getAcquereur() != null ? rdv.getAcquereur().getId() : null))
                .orElse(SecurityUtils.isAcquereur());
    }

    // ------------------------------------------------------------------ Projets de construction

    public boolean voitProjet(Long projetId) {
        if (SecurityUtils.isAdmin()) return true;
        return projetRepository.findById(projetId)
                .map(p -> projetAcces.estProprietaire(p) || projetAcces.estSocieteDestinataire(p))
                .orElse(true);
    }

    public boolean traiteProjet(Long projetId) {
        if (SecurityUtils.isAdmin()) return true;
        return projetRepository.findById(projetId)
                .map(projetAcces::estSocieteDestinataire)
                .orElse(SecurityUtils.isAgent());
    }

    public boolean possedeProjet(Long projetId) {
        if (SecurityUtils.isAdmin()) return true;
        return projetRepository.findById(projetId)
                .map(projetAcces::estProprietaire)
                .orElse(SecurityUtils.isAcquereur());
    }

    public boolean traiteProposition(Long propositionId) {
        if (SecurityUtils.isAdmin()) return true;
        return propositionRepository.findById(propositionId)
                .map(p -> projetAcces.estSocieteDestinataire(p.getProjet()))
                .orElse(SecurityUtils.isAgent());
    }

    public boolean possedeProposition(Long propositionId) {
        if (SecurityUtils.isAdmin()) return true;
        return propositionRepository.findById(propositionId)
                .map(p -> projetAcces.estProprietaire(p.getProjet()))
                .orElse(SecurityUtils.isAcquereur());
    }

    // ------------------------------------------------------------------ Comptes, notifications, KYC

    public boolean possedeNotification(Long notificationId) {
        if (SecurityUtils.isAdmin()) return true;
        return notificationRepository.findById(notificationId)
                .map(n -> estUtilisateur(n.getUtilisateur() != null ? n.getUtilisateur().getId() : null))
                .orElse(true);
    }

    /** L'agent lui-même, ou le responsable de sa société. */
    public boolean voitAgent(Long agentId) {
        if (SecurityUtils.isAdmin() || estUtilisateur(agentId)) return true;
        return gereAgent(agentId);
    }

    /** Responsable de la société de l'agent. */
    public boolean gereAgent(Long agentId) {
        if (SecurityUtils.isAdmin()) return true;
        return agentRepository.findById(agentId)
                .map(a -> estResponsableDe(a.getSocietePromotrice()))
                .orElse(SecurityUtils.isResponsableSociete());
    }

    public boolean voitDocumentKyc(Long documentId) {
        if (SecurityUtils.isAdmin()) return true;
        return documentKycRepository.findById(documentId)
                .map(d -> estResponsableDe(d.getSocietePromotrice()))
                .orElse(SecurityUtils.isResponsableSociete());
    }

    // ------------------------------------------------------------------ Outils

    private <T> boolean gere(Long id, Function<Long, Optional<T>> recherche, Function<T, SocietePromotrice> societe) {
        if (SecurityUtils.isAdmin()) return true;
        if (id == null || !SecurityUtils.isResponsableSociete()) return false;
        return recherche.apply(id).map(e -> estResponsableDe(societe.apply(e))).orElse(true);
    }

    private static boolean estUtilisateur(Long utilisateurId) {
        return utilisateurId != null && Objects.equals(utilisateurId, SecurityUtils.getCurrentUserId());
    }

    private static boolean estResponsableDe(SocietePromotrice societe) {
        return societe != null
                && SecurityUtils.isResponsableSociete()
                && Objects.equals(societe.getId(), SecurityUtils.getCurrentSocieteId());
    }

    private static boolean estAgentDe(SocietePromotrice societe) {
        return societe != null
                && SecurityUtils.isAgent()
                && Objects.equals(societe.getId(), SecurityUtils.getCurrentSocieteId());
    }

    /** Agent chargé du dossier, ou responsable de la société. */
    private static boolean suit(AgentPromoteur agentCharge, SocietePromotrice societe) {
        boolean agentDuDossier = agentCharge != null && estUtilisateur(agentCharge.getId());
        return agentDuDossier || estResponsableDe(societe);
    }

    private static SocietePromotrice societeDuBien(BienFoncier bien) {
        return bien != null ? bien.societeGestionnaire() : null;
    }

    /** Société du bien visité, sinon du créneau, sinon de l'agent (rendez-vous au siège). */
    private static SocietePromotrice societeDuRendezVous(RendezVous rdv) {
        if (rdv.getBienFoncier() != null && rdv.getBienFoncier().societeGestionnaire() != null) {
            return rdv.getBienFoncier().societeGestionnaire();
        }
        if (rdv.getCreneau() != null && rdv.getCreneau().getSocietePromotrice() != null) {
            return rdv.getCreneau().getSocietePromotrice();
        }
        return rdv.getAgentPromoteur() != null ? rdv.getAgentPromoteur().getSocietePromotrice() : null;
    }

    private static SocietePromotrice societeDuMedia(MediaFoncier media) {
        if (media == null) return null;
        if (media.getProgrammeFoncier() != null) return media.getProgrammeFoncier().getSocietePromotrice();
        if (media.getBienFoncier() != null) return media.getBienFoncier().societeGestionnaire();
        if (media.getModelMaison() != null) return media.getModelMaison().getSocietePromotrice();
        return null;
    }
}
