package com.example.foncierback.service;

import com.example.foncierback.common.exception.ResourceNotFoundException;
import com.example.foncierback.config.security.SecurityUtils;
import com.example.foncierback.entity.BienFoncier;
import com.example.foncierback.entity.ModelMaison;
import com.example.foncierback.entity.ProgrammeFoncier;
import com.example.foncierback.entity.SocietePromotrice;
import com.example.foncierback.entity.enums.StatutAgrement;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Règle de publication du catalogue : rien n'est publié tant que l'agrément de la société n'est pas validé.
 * <ul>
 *   <li>visiteur, acquéreur, agent d'une autre société : seulement les sociétés {@code VERIFIER} ;</li>
 *   <li>agent de la société : tout son propre catalogue, quel que soit l'agrément ;</li>
 *   <li>administrateur : tout.</li>
 * </ul>
 * Un programme en brouillon (non publié), ses lots, son plan et ses médias ne sont visibles que
 * de la société qui le gère et de l'administrateur.
 * Un élément masqué est signalé comme introuvable (404) pour ne pas révéler son existence.
 */
@Component
public class VisibiliteCatalogue {

    public boolean estPubliee(SocietePromotrice societe) {
        return societe != null && societe.getStatutAgrement() == StatutAgrement.VERIFIER;
    }

    public boolean estVisible(SocietePromotrice societe) {
        if (SecurityUtils.isAdmin()) return true;
        if (societe == null) return false;
        if (SecurityUtils.isAgent() && Objects.equals(societe.getId(), SecurityUtils.getCurrentSocieteId())) return true;
        return estPubliee(societe);
    }

    /** Administrateur, ou agent de la société : voit aussi ce qui n'est pas encore publié. */
    public boolean gere(SocietePromotrice societe) {
        if (SecurityUtils.isAdmin()) return true;
        return societe != null && SecurityUtils.isAgent()
                && Objects.equals(societe.getId(), SecurityUtils.getCurrentSocieteId());
    }

    public boolean estVisible(ProgrammeFoncier programme) {
        if (programme == null || !estVisible(programme.getSocietePromotrice())) return false;
        return programme.estPublie() || gere(programme.getSocietePromotrice());
    }

    public boolean estVisible(BienFoncier bien) {
        if (bien == null || !estVisible(bien.societeGestionnaire())) return false;
        return bien.estPublie() || gere(bien.societeGestionnaire());
    }

    /** Les modèles sans société forment le catalogue commun de la plateforme. */
    public boolean estVisible(ModelMaison modele) {
        return modele != null && (modele.getSocietePromotrice() == null || estVisible(modele.getSocietePromotrice()));
    }

    public SocietePromotrice exigerVisible(SocietePromotrice societe, Long id) {
        if (!estVisible(societe)) throw new ResourceNotFoundException("Société promotrice introuvable avec l'identifiant : " + id);
        return societe;
    }

    public <T extends ProgrammeFoncier> T exigerVisible(T programme, Long id) {
        if (!estVisible(programme)) throw new ResourceNotFoundException("Programme foncier introuvable avec l'identifiant : " + id);
        return programme;
    }

    public <T extends BienFoncier> T exigerVisible(T bien, Long id) {
        if (!estVisible(bien)) throw new ResourceNotFoundException("Bien foncier introuvable avec l'identifiant : " + id);
        return bien;
    }

    public ModelMaison exigerVisible(ModelMaison modele, Long id) {
        if (!estVisible(modele)) throw new ResourceNotFoundException("Modèle de maison introuvable avec l'identifiant : " + id);
        return modele;
    }

    /** Garde les seuls éléments visibles d'une liste, selon une règle propre à l'élément. */
    public <T> List<T> garder(Collection<T> elements, Predicate<T> visible) {
        if (SecurityUtils.isAdmin()) return List.copyOf(elements);
        return elements.stream().filter(visible).toList();
    }

    /** Garde les seuls éléments visibles d'une liste, selon la société qui les publie. */
    public <T> List<T> filtrer(Collection<T> elements, Function<T, SocietePromotrice> societe) {
        if (SecurityUtils.isAdmin()) return List.copyOf(elements);
        return elements.stream().filter(e -> estVisible(societe.apply(e))).toList();
    }
}
