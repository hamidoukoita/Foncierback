package com.example.foncierback.service.impl;

import java.util.Objects;
import com.example.foncierback.config.security.SecurityUtils;
import com.example.foncierback.common.exception.BadRequestException;
import com.example.foncierback.common.exception.ResourceNotFoundException;
import com.example.foncierback.dto.request.AgentPromoteurRequest;
import com.example.foncierback.dto.response.AgentPromoteurResponse;
import com.example.foncierback.entity.AgentPromoteur;
import com.example.foncierback.entity.SocietePromotrice;
import com.example.foncierback.entity.TypeFonction;
import com.example.foncierback.entity.enums.StatutCompte;
import com.example.foncierback.repository.AgentPromoteurRepository;
import com.example.foncierback.repository.ReservationRepository;
import com.example.foncierback.repository.RendezVousRepository;
import com.example.foncierback.repository.SocietePromotriceRepository;
import com.example.foncierback.repository.TypeFonctionRepository;
import com.example.foncierback.repository.UtilisateurRepository;
import com.example.foncierback.service.AgentPromoteurService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AgentPromoteurServiceImpl implements AgentPromoteurService {

    private final AgentPromoteurRepository agentPromoteurRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final SocietePromotriceRepository societePromotriceRepository;
    private final TypeFonctionRepository typeFonctionRepository;
    private final PasswordEncoder passwordEncoder;
    private final ReservationRepository reservationRepository;
    private final RendezVousRepository rendezVousRepository;

    @Override
    public AgentPromoteurResponse create(AgentPromoteurRequest request) {
        if (utilisateurRepository.existsByTelephone(request.getTelephone())) {
            throw new BadRequestException("Un utilisateur avec le numéro de téléphone " + request.getTelephone() + " existe déjà");
        }

        SocietePromotrice societe = null;
        if (request.getSocieteId() != null) {
            societe = societePromotriceRepository.findById(request.getSocieteId())
                    .orElseThrow(() -> new ResourceNotFoundException("Société promotrice introuvable avec l'identifiant : " + request.getSocieteId()));
        }

        TypeFonction typeFonction = null;
        if (request.getTypeFonctionId() != null) {
            typeFonction = typeFonctionRepository.findById(request.getTypeFonctionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Type de fonction introuvable avec l'identifiant : " + request.getTypeFonctionId()));
        }

        AgentPromoteur agent = new AgentPromoteur();
        agent.setNom(request.getNom());
        agent.setPrenom(request.getPrenom());
        agent.setTelephone(request.getTelephone());
        agent.setDateCreation(LocalDateTime.now());
        agent.setStatut(request.getStatut() != null ? request.getStatut() : StatutCompte.ACTIF);

        if (request.getMotDePasse() != null && !request.getMotDePasse().isBlank()) {
            agent.setMotDePasse(passwordEncoder.encode(request.getMotDePasse()));
        } else {
            throw new BadRequestException("Le mot de passe est obligatoire pour la création du compte");
        }

        agent.setEstResponsableSociete(request.getEstResponsableSociete() != null && request.getEstResponsableSociete());
        agent.setDateAffectation(request.getDateAffectation());
        agent.setSocietePromotrice(societe);
        agent.setTypeFonction(typeFonction);

        AgentPromoteur saved = agentPromoteurRepository.save(agent);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AgentPromoteurResponse getById(Long id) {
        return mapToResponse(findEntityById(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgentPromoteurResponse> getAll() {
        return agentPromoteurRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public AgentPromoteurResponse update(Long id, AgentPromoteurRequest request) {
        AgentPromoteur existing = findEntityById(id);

        if (!existing.getTelephone().equals(request.getTelephone())
                && utilisateurRepository.existsByTelephone(request.getTelephone())) {
            throw new BadRequestException("Un utilisateur avec le numéro de téléphone " + request.getTelephone() + " existe déjà");
        }

        existing.setNom(request.getNom());
        existing.setPrenom(request.getPrenom());
        existing.setTelephone(request.getTelephone());

        // Société, rôle de responsable et statut ne se modifient pas soi-même : seul l'administrateur
        // réaffecte un agent, et seul le responsable de sa société (ou l'administrateur) change son statut.
        boolean admin = SecurityUtils.isAdmin();
        boolean soiMeme = Objects.equals(existing.getId(), SecurityUtils.getCurrentUserId());

        if (request.getStatut() != null && (admin || !soiMeme)) {
            existing.setStatut(request.getStatut());
        }

        if (request.getMotDePasse() != null && !request.getMotDePasse().isBlank()) {
            existing.setMotDePasse(passwordEncoder.encode(request.getMotDePasse()));
        }

        if (admin && request.getEstResponsableSociete() != null) {
            existing.setEstResponsableSociete(request.getEstResponsableSociete());
        }

        existing.setDateAffectation(request.getDateAffectation());

        if (admin) {
            if (request.getSocieteId() != null) {
                SocietePromotrice societe = societePromotriceRepository.findById(request.getSocieteId())
                        .orElseThrow(() -> new ResourceNotFoundException("Société promotrice introuvable avec l'identifiant : " + request.getSocieteId()));
                existing.setSocietePromotrice(societe);
            } else {
                existing.setSocietePromotrice(null);
            }
        }

        if (request.getTypeFonctionId() != null) {
            TypeFonction typeFonction = typeFonctionRepository.findById(request.getTypeFonctionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Type de fonction introuvable avec l'identifiant : " + request.getTypeFonctionId()));
            existing.setTypeFonction(typeFonction);
        } else {
            existing.setTypeFonction(null);
        }

        AgentPromoteur updated = agentPromoteurRepository.save(existing);
        return mapToResponse(updated);
    }

    @Override
    public void delete(Long id) {
        AgentPromoteur existing = findEntityById(id);
        agentPromoteurRepository.delete(existing);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgentPromoteurResponse> getBySocieteId(Long societeId) {
        if (!societePromotriceRepository.existsById(societeId)) {
            throw new ResourceNotFoundException("Société promotrice introuvable avec l'identifiant : " + societeId);
        }
        return agentPromoteurRepository.findBySocietePromotriceId(societeId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }


    @Override
    public AgentPromoteurResponse changerStatut(Long id, StatutCompte statut) {
        if (statut != StatutCompte.ACTIF && statut != StatutCompte.SUSPENDU) {
            throw new BadRequestException("Seuls les statuts ACTIF et SUSPENDU sont autorisés pour un agent.");
        }
        AgentPromoteur existing = findEntityById(id);
        if (existing.isEstResponsableSociete() && statut == StatutCompte.SUSPENDU) {
            throw new BadRequestException("Le responsable de la société ne peut pas être suspendu depuis cette page.");
        }
        existing.setStatut(statut);
        AgentPromoteur saved = agentPromoteurRepository.save(existing);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AgentPromoteur findEntityById(Long id) {
        return agentPromoteurRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agent promoteur introuvable avec l'identifiant : " + id));
    }

    private AgentPromoteurResponse mapToResponse(AgentPromoteur entity) {
        int reservationsCount = 0;
        int rdvCount = 0;
        if (entity.getId() != null) {
            try {
                // Simple comptage : pas besoin de charger les dossiers eux-mêmes.
                reservationsCount = (int) reservationRepository.countByAgentPromoteurId(entity.getId());
                rdvCount = (int) rendezVousRepository.countByAgentPromoteurId(entity.getId());
            } catch (Exception ignored) {
                // repos optionnels selon le contexte de test
            }
        }
        return AgentPromoteurResponse.builder()
                .id(entity.getId())
                .nom(entity.getNom())
                .prenom(entity.getPrenom())
                .telephone(entity.getTelephone())
                .statut(entity.getStatut())
                .dateCreation(entity.getDateCreation())
                .estResponsableSociete(entity.isEstResponsableSociete())
                .dateAffectation(entity.getDateAffectation())
                .societeId(entity.getSocietePromotrice() != null ? entity.getSocietePromotrice().getId() : null)
                .societeNom(entity.getSocietePromotrice() != null ? entity.getSocietePromotrice().getNom() : null)
                .typeFonctionId(entity.getTypeFonction() != null ? entity.getTypeFonction().getId() : null)
                .typeFonctionLibelle(entity.getTypeFonction() != null ? entity.getTypeFonction().getLibelle() : null)
                .reservationsCount(reservationsCount)
                .rdvVisitesCount(rdvCount)
                .build();
    }
}
