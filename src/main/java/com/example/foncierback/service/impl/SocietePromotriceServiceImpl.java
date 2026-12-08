package com.example.foncierback.service.impl;

import com.example.foncierback.service.VisibiliteCatalogue;
import com.example.foncierback.common.exception.BadRequestException;
import com.example.foncierback.config.security.SecurityUtils;
import com.example.foncierback.common.exception.ResourceNotFoundException;
import com.example.foncierback.dto.request.ReglesReservationRequest;
import com.example.foncierback.dto.request.ReglesConstructionRequest;
import com.example.foncierback.dto.request.SocietePromotriceRequest;
import com.example.foncierback.dto.response.SocietePromotriceResponse;
import com.example.foncierback.entity.SocietePromotrice;
import com.example.foncierback.entity.enums.StatutAgrement;
import com.example.foncierback.repository.SocietePromotriceRepository;
import com.example.foncierback.service.ReglesReservationResolver;
import com.example.foncierback.service.SocietePromotriceService;
import com.example.foncierback.service.StockageImage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class SocietePromotriceServiceImpl implements SocietePromotriceService {

    private static final String DOSSIER_LOGOS = "logos";
    private static final String PREFIXE_URL_LOGOS = "/uploads/logos/";
    private static final long TAILLE_MAX_LOGO_OCTETS = 2L * 1024 * 1024;

    private final SocietePromotriceRepository societePromotriceRepository;
    private final StockageImage stockageImage;
    private final ReglesReservationResolver reglesResolver;
    private final VisibiliteCatalogue visibilite;
    @Override
    public SocietePromotriceResponse create(SocietePromotriceRequest request) {
        if (societePromotriceRepository.existsByNom(request.getNom())) {
            throw new BadRequestException("Une société promotrice avec le nom '" + request.getNom() + "' existe déjà");
        }
        if (request.getEmail() != null && !request.getEmail().isBlank()
                && societePromotriceRepository.existsByEmail(request.getEmail())) {
            throw new BadRequestException("Une société promotrice avec l'email '" + request.getEmail() + "' existe déjà");
        }
        if (request.getNif() != null && !request.getNif().isBlank()
                && societePromotriceRepository.existsByNif(request.getNif())) {
            throw new BadRequestException("Une société promotrice avec le NIF '" + request.getNif() + "' existe déjà");
        }
        if (request.getNumeroAgrement() != null && !request.getNumeroAgrement().isBlank()
                && societePromotriceRepository.existsByNumeroAgrement(request.getNumeroAgrement())) {
            throw new BadRequestException("Une société promotrice avec le numéro d'agrément '" + request.getNumeroAgrement() + "' existe déjà");
        }

        SocietePromotrice entity = SocietePromotrice.builder()
                .nom(request.getNom())
                .adresse(request.getAdresse())
                .telephone(request.getTelephone())
                .email(request.getEmail())
                .nif(request.getNif())
                .numeroAgrement(request.getNumeroAgrement())
                .dateAgrement(request.getDateAgrement())
                .statutAgrement(request.getStatutAgrement() != null ? request.getStatutAgrement() : StatutAgrement.EN_ATTENTE)
                .logoUrl(request.getLogoUrl())
                .siteWeb(request.getSiteWeb())
                .description(request.getDescription())
                .build();

        SocietePromotrice saved = societePromotriceRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public SocietePromotriceResponse getById(Long id) {
        return mapToResponse(visibilite.exigerVisible(findEntityById(id), id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SocietePromotriceResponse> getAll() {
        return visibilite.filtrer(societePromotriceRepository.findAll(), societe -> societe)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SocietePromotriceResponse> getByStatutAgrement(StatutAgrement statutAgrement) {
        return visibilite.filtrer(societePromotriceRepository.findByStatutAgrement(statutAgrement), societe -> societe)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public SocietePromotriceResponse update(Long id, SocietePromotriceRequest request) {
        SocietePromotrice existing = findEntityById(id);

        if (!existing.getNom().equalsIgnoreCase(request.getNom())
                && societePromotriceRepository.existsByNom(request.getNom())) {
            throw new BadRequestException("Une société promotrice avec le nom '" + request.getNom() + "' existe déjà");
        }

        if (request.getEmail() != null && !request.getEmail().equalsIgnoreCase(existing.getEmail())
                && societePromotriceRepository.existsByEmail(request.getEmail())) {
            throw new BadRequestException("Une société promotrice avec l'email '" + request.getEmail() + "' existe déjà");
        }

        if (request.getNif() != null && !request.getNif().equalsIgnoreCase(existing.getNif())
                && societePromotriceRepository.existsByNif(request.getNif())) {
            throw new BadRequestException("Une société promotrice avec le NIF '" + request.getNif() + "' existe déjà");
        }

        if (request.getNumeroAgrement() != null && !request.getNumeroAgrement().equalsIgnoreCase(existing.getNumeroAgrement())
                && societePromotriceRepository.existsByNumeroAgrement(request.getNumeroAgrement())) {
            throw new BadRequestException("Une société promotrice avec le numéro d'agrément '" + request.getNumeroAgrement() + "' existe déjà");
        }

        existing.setNom(request.getNom());
        existing.setAdresse(request.getAdresse());
        existing.setTelephone(request.getTelephone());
        existing.setEmail(request.getEmail());
        existing.setSiteWeb(request.getSiteWeb());
        if (request.getLogoUrl() != null) {
            existing.setLogoUrl(request.getLogoUrl());
        }
        if (request.getDescription() != null) {
            existing.setDescription(request.getDescription());
        }

        // Identifiants légaux et statut d'agrément : réservés à l'administration
        // (sinon une société pourrait valider elle-même son agrément).
        if (SecurityUtils.isAdmin()) {
            existing.setNif(request.getNif());
            existing.setNumeroAgrement(request.getNumeroAgrement());
            existing.setDateAgrement(request.getDateAgrement());
            if (request.getStatutAgrement() != null) {
                existing.setStatutAgrement(request.getStatutAgrement());
            }
        }

        SocietePromotrice updated = societePromotriceRepository.save(existing);
        return mapToResponse(updated);
    }

    @Override
    public SocietePromotriceResponse updateReglesReservation(Long id, ReglesReservationRequest request) {
        SocietePromotrice existing = findEntityById(id);
        existing.setDelaiAttributionHeures(request.getDelaiAttributionHeures());
        existing.setReservationsMaxParBien(request.getReservationsMax());
        existing.setReservationMultiple(request.getReservationsMax() > 1);
        existing.setPrixReservation(request.getPrixReservation());
        if (request.getPourcentageRemboursementAnnulation() != null) {
            existing.setPourcentageRemboursementAnnulation(request.getPourcentageRemboursementAnnulation());
        }
        return mapToResponse(societePromotriceRepository.save(existing));
    }

    @Override
    public SocietePromotriceResponse updateReglesConstruction(Long id, ReglesConstructionRequest request) {
        SocietePromotrice existing = findEntityById(id);
        java.math.BigDecimal minimum = request.getBudgetMinimumConstruction();
        existing.setBudgetMinimumConstruction(minimum == null || minimum.signum() == 0 ? null : minimum);
        return mapToResponse(societePromotriceRepository.save(existing));
    }

    @Override
    public SocietePromotriceResponse updateLogo(Long id, MultipartFile fichier) {
        SocietePromotrice existing = findEntityById(id);
        String nomFichier = stockageImage.enregistrer(fichier, DOSSIER_LOGOS, TAILLE_MAX_LOGO_OCTETS);
        String ancien = existing.getLogoUrl();
        existing.setLogoUrl(PREFIXE_URL_LOGOS + nomFichier);
        SocietePromotriceResponse response = mapToResponse(societePromotriceRepository.save(existing));
        if (ancien != null && ancien.startsWith(PREFIXE_URL_LOGOS)) {
            stockageImage.supprimer(DOSSIER_LOGOS, ancien.substring(PREFIXE_URL_LOGOS.length()));
        }
        return response;
    }

    @Override
    public SocietePromotriceResponse terminerParametrageInitial(Long id) {
        SocietePromotrice existing = findEntityById(id);
        existing.setParametrageInitialFait(Boolean.TRUE);
        return mapToResponse(societePromotriceRepository.save(existing));
    }

    @Override
    public void delete(Long id) {
        SocietePromotrice existing = findEntityById(id);
        societePromotriceRepository.delete(existing);
    }

    @Override
    @Transactional(readOnly = true)
    public SocietePromotrice findEntityById(Long id) {
        return societePromotriceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Société promotrice introuvable avec l'identifiant : " + id));
    }

    private SocietePromotriceResponse mapToResponse(SocietePromotrice entity) {
        return SocietePromotriceResponse.builder()
                .id(entity.getId())
                .nom(entity.getNom())
                .adresse(entity.getAdresse())
                .telephone(entity.getTelephone())
                .email(entity.getEmail())
                .nif(entity.getNif())
                .numeroAgrement(entity.getNumeroAgrement())
                .dateAgrement(entity.getDateAgrement())
                .statutAgrement(entity.getStatutAgrement())
                .logoUrl(entity.getLogoUrl())
                .siteWeb(entity.getSiteWeb())
                .description(entity.getDescription())
                .delaiAttributionHeures(entity.getDelaiAttributionHeures() != null
                        ? entity.getDelaiAttributionHeures()
                        : ReglesReservationResolver.DELAI_PAR_DEFAUT_HEURES)
                .reservationMultiple(reglesResolver.autoriseReservationMultiple(entity))
                .reservationsMax(reglesResolver.reservationsMax(entity))
                .prixReservation(entity.getPrixReservation() != null
                        ? entity.getPrixReservation()
                        : ReglesReservationResolver.PRIX_PAR_DEFAUT)
                .pourcentageRemboursementAnnulation(reglesResolver.pourcentageRemboursement(entity))
                .budgetMinimumConstruction(entity.getBudgetMinimumConstruction())
                .parametrageInitialFait(Boolean.TRUE.equals(entity.getParametrageInitialFait()))
                .build();
    }
}
