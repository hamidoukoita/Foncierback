package com.example.foncierback.service.impl;

import com.example.foncierback.common.exception.BadRequestException;
import com.example.foncierback.common.exception.ResourceNotFoundException;
import com.example.foncierback.dto.request.ProgrammeFoncierRequest;
import com.example.foncierback.dto.response.ProgrammeFoncierResponse;
import com.example.foncierback.entity.ProgrammeFoncier;
import com.example.foncierback.entity.SocietePromotrice;
import com.example.foncierback.entity.enums.StatutAgrement;
import com.example.foncierback.entity.enums.StatutProgramme;
import com.example.foncierback.entity.enums.StatutParcelle;
import com.example.foncierback.repository.LotProgrammeRepository;
import com.example.foncierback.repository.ProgrammeFoncierRepository;
import com.example.foncierback.repository.SocietePromotriceRepository;
import com.example.foncierback.service.VisibiliteCatalogue;
import com.example.foncierback.service.ProgrammeFoncierService;
import com.example.foncierback.service.CouvertureResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ProgrammeFoncierServiceImpl implements ProgrammeFoncierService {

    private final ProgrammeFoncierRepository programmeFoncierRepository;
    private final SocietePromotriceRepository societePromotriceRepository;
    private final LotProgrammeRepository lotProgrammeRepository;
    private final CouvertureResolver couvertureResolver;
    private final VisibiliteCatalogue visibilite;

    @Override
    public ProgrammeFoncierResponse create(ProgrammeFoncierRequest request) {
        if (programmeFoncierRepository.existsByNom(request.getNom())) {
            throw new BadRequestException("Un programme foncier avec le nom '" + request.getNom() + "' existe déjà");
        }
        if (programmeFoncierRepository.existsByNumeroTitreMere(request.getNumeroTitreMere())) {
            throw new BadRequestException("Un programme foncier avec le titre mère '" + request.getNumeroTitreMere() + "' existe déjà");
        }

        SocietePromotrice societe = null;
        if (request.getSocieteId() != null) {
            societe = societePromotriceRepository.findById(request.getSocieteId())
                    .orElseThrow(() -> new ResourceNotFoundException("Société promotrice introuvable avec l'identifiant : " + request.getSocieteId()));
            if (societe.getStatutAgrement() != com.example.foncierback.entity.enums.StatutAgrement.VERIFIER) {
                throw new IllegalStateException("La société n'a pas encore validé son dossier KYC. Création de programme bloquée.");
            }
        }

        ProgrammeFoncier programme = ProgrammeFoncier.builder()
                .nom(request.getNom())
                .description(request.getDescription())
                .lieu(request.getLieu())
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .numeroTitreMere(request.getNumeroTitreMere())
                .superficieTotale(request.getSuperficieTotale())
                .statut(request.getStatut())
                .dateCreation(LocalDateTime.now())
                .avancement(request.getAvancement() != null ? request.getAvancement() : 0)
                .eauSomapep(Boolean.TRUE.equals(request.getEauSomapep()))
                .electriciteEdm(Boolean.TRUE.equals(request.getElectriciteEdm()))
                .voirieBitumee(Boolean.TRUE.equals(request.getVoirieBitumee()))
                .societePromotrice(societe)
                // Créé en brouillon : la société décide ensuite quand le publier.
                .publie(false)
                .build();

        ProgrammeFoncier saved = programmeFoncierRepository.save(programme);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ProgrammeFoncierResponse getById(Long id) {
        return mapToResponse(visibilite.exigerVisible(findEntityById(id), id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProgrammeFoncierResponse> getAll() {
        return visibles(programmeFoncierRepository.findAll());
    }

    @Override
    public ProgrammeFoncierResponse update(Long id, ProgrammeFoncierRequest request) {
        ProgrammeFoncier existing = findEntityById(id);

        if (!existing.getNom().equalsIgnoreCase(request.getNom())
                && programmeFoncierRepository.existsByNomAndIdNot(request.getNom(), id)) {
            throw new BadRequestException("Un programme foncier avec le nom '" + request.getNom() + "' existe déjà");
        }
        if (!existing.getNumeroTitreMere().equalsIgnoreCase(request.getNumeroTitreMere())
                && programmeFoncierRepository.existsByNumeroTitreMereAndIdNot(request.getNumeroTitreMere(), id)) {
            throw new BadRequestException("Un programme foncier avec le titre mère '" + request.getNumeroTitreMere() + "' existe déjà");
        }

        SocietePromotrice societe = null;
        if (request.getSocieteId() != null) {
            societe = societePromotriceRepository.findById(request.getSocieteId())
                    .orElseThrow(() -> new ResourceNotFoundException("Société promotrice introuvable avec l'identifiant : " + request.getSocieteId()));
        }

        existing.setNom(request.getNom());
        existing.setDescription(request.getDescription());
        existing.setLieu(request.getLieu());
        existing.setLatitude(request.getLatitude());
        existing.setLongitude(request.getLongitude());
        existing.setNumeroTitreMere(request.getNumeroTitreMere());
        existing.setSuperficieTotale(request.getSuperficieTotale());
        existing.setStatut(request.getStatut());
        if (request.getAvancement() != null) {
            existing.setAvancement(request.getAvancement());
        }
        existing.setEauSomapep(Boolean.TRUE.equals(request.getEauSomapep()));
        existing.setElectriciteEdm(Boolean.TRUE.equals(request.getElectriciteEdm()));
        existing.setVoirieBitumee(Boolean.TRUE.equals(request.getVoirieBitumee()));
        existing.setSocietePromotrice(societe);

        ProgrammeFoncier updated = programmeFoncierRepository.save(existing);
        return mapToResponse(updated);
    }

    @Override
    public ProgrammeFoncierResponse changerPublication(Long id, boolean publier) {
        ProgrammeFoncier programme = findEntityById(id);
        if (programme.estPublie() == publier) return mapToResponse(programme);

        if (publier) {
            SocietePromotrice societe = programme.getSocietePromotrice();
            if (societe == null || societe.getStatutAgrement() != StatutAgrement.VERIFIER) {
                throw new BadRequestException("Votre agrément doit être validé avant de publier un programme.");
            }
            programme.setDatePublication(LocalDateTime.now());
        } else {
            // Des acquéreurs suivent déjà ces lots : ils doivent pouvoir continuer à les consulter.
            long engages = lotProgrammeRepository.countByProgrammeFoncierIdAndStatut(id, StatutParcelle.RESERVER)
                    + lotProgrammeRepository.countByProgrammeFoncierIdAndStatut(id, StatutParcelle.VENDUE);
            if (engages > 0) {
                throw new BadRequestException("Ce programme a " + engages
                        + " lot(s) réservé(s) ou vendu(s) : il ne peut plus être retiré de la publication.");
            }
            programme.setDatePublication(null);
        }
        programme.setPublie(publier);
        return mapToResponse(programmeFoncierRepository.save(programme));
    }

    @Override
    public void delete(Long id) {
        ProgrammeFoncier existing = findEntityById(id);
        programmeFoncierRepository.delete(existing);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProgrammeFoncierResponse> search(String keyword) {
        return visibles(programmeFoncierRepository.findByNomContainingIgnoreCaseOrLieuContainingIgnoreCase(keyword, keyword));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProgrammeFoncierResponse> filterByStatut(StatutProgramme statut) {
        return visibles(programmeFoncierRepository.findByStatut(statut));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProgrammeFoncierResponse> findBySociete(Long societeId) {
        if (!societePromotriceRepository.existsById(societeId)) {
            throw new ResourceNotFoundException("Société promotrice introuvable avec l'identifiant : " + societeId);
        }
        return visibles(programmeFoncierRepository.findBySocietePromotriceId(societeId));
    }

    @Override
    @Transactional(readOnly = true)
    public ProgrammeFoncier findEntityById(Long id) {
        return programmeFoncierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Programme foncier introuvable avec l'identifiant : " + id));
    }

    /** Programmes publiés des sociétés agréées ; la société gestionnaire voit aussi ses brouillons (voir {@link VisibiliteCatalogue}). */
    private List<ProgrammeFoncierResponse> visibles(List<ProgrammeFoncier> programmes) {
        return visibilite.garder(programmes, visibilite::estVisible)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private ProgrammeFoncierResponse mapToResponse(ProgrammeFoncier entity) {
        int totalLots = (int) lotProgrammeRepository.countByProgrammeFoncierId(entity.getId());
        int lotsDisponibles = (int) lotProgrammeRepository.countByProgrammeFoncierIdAndStatut(entity.getId(), StatutParcelle.DISPONIBLE);
        int lotsVendus = (int) lotProgrammeRepository.countByProgrammeFoncierIdAndStatut(entity.getId(), StatutParcelle.VENDUE);
        return ProgrammeFoncierResponse.builder()
                .id(entity.getId())
                .imageUrl(couvertureResolver.pourProgramme(entity.getId()))
                .nombrePanoramas(couvertureResolver.panoramasProgramme(entity.getId()))
                .nom(entity.getNom())
                .description(entity.getDescription())
                .lieu(entity.getLieu())
                .latitude(entity.getLatitude())
                .longitude(entity.getLongitude())
                .numeroTitreMere(entity.getNumeroTitreMere())
                .superficieTotale(entity.getSuperficieTotale())
                .statut(entity.getStatut())
                .dateCreation(entity.getDateCreation())
                .publie(entity.estPublie())
                .datePublication(entity.getDatePublication())
                .avancement(entity.getAvancement())
                .eauSomapep(entity.getEauSomapep())
                .electriciteEdm(entity.getElectriciteEdm())
                .voirieBitumee(entity.getVoirieBitumee())
                .societeId(entity.getSocietePromotrice() != null ? entity.getSocietePromotrice().getId() : null)
                .societeNom(entity.getSocietePromotrice() != null ? entity.getSocietePromotrice().getNom() : null)
                .societeLogoUrl(entity.getSocietePromotrice() != null ? entity.getSocietePromotrice().getLogoUrl() : null)
                .totalLots(totalLots)
                .lotsDisponibles(lotsDisponibles)
                .lotsVendus(lotsVendus)
                .planMasseId(entity.getPlanMasse() != null ? entity.getPlanMasse().getId() : null)
                .build();
    }
}
