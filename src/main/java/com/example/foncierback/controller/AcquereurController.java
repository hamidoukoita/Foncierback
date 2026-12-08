package com.example.foncierback.controller;

import com.example.foncierback.common.response.ApiResponse;
import com.example.foncierback.dto.request.AcquereurRequest;
import com.example.foncierback.dto.request.IdentiteRequest;
import com.example.foncierback.dto.response.AcquereurResponse;
import com.example.foncierback.service.AcquereurService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/acquereurs")
@RequiredArgsConstructor
@Tag(name = "Acquéreurs", description = "Gestion des profils acquéreurs")
public class AcquereurController {

    private final AcquereurService acquereurService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Créer un nouvel acquéreur")
    public ResponseEntity<ApiResponse<AcquereurResponse>> create(@Valid @RequestBody AcquereurRequest request) {
        AcquereurResponse response = acquereurService.create(request);
        return new ResponseEntity<>(new ApiResponse<>(true, "Acquéreur créé avec succès", response), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @securityUtils.isOwnerOrAdmin(#id)")
    @Operation(summary = "Récupérer un acquéreur par son ID")
    public ResponseEntity<ApiResponse<AcquereurResponse>> getById(@PathVariable Long id) {
        AcquereurResponse response = acquereurService.getById(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Acquéreur récupéré avec succès", response));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Lister tous les acquéreurs")
    public ResponseEntity<ApiResponse<List<AcquereurResponse>>> getAll() {
        List<AcquereurResponse> list = acquereurService.getAll();
        return ResponseEntity.ok(new ApiResponse<>(true, "Liste des acquéreurs", list));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @securityUtils.isOwnerOrAdmin(#id)")
    @Operation(summary = "Modifier les informations d'un acquéreur")
    public ResponseEntity<ApiResponse<AcquereurResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody AcquereurRequest request
    ) {
        AcquereurResponse response = acquereurService.update(id, request);
        return ResponseEntity.ok(new ApiResponse<>(true, "Acquéreur mis à jour avec succès", response));
    }

    @PatchMapping("/{id}/identite")
    @PreAuthorize("hasRole('ADMIN') or @securityUtils.isOwnerOrAdmin(#id)")
    @Operation(summary = "Modifier le nom et le prénom de l'acquéreur")
    public ResponseEntity<ApiResponse<AcquereurResponse>> modifierIdentite(
            @PathVariable Long id,
            @Valid @RequestBody IdentiteRequest request
    ) {
        AcquereurResponse response = acquereurService.modifierIdentite(id, request);
        return ResponseEntity.ok(new ApiResponse<>(true, "Profil mis à jour", response));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @securityUtils.isOwnerOrAdmin(#id)")
    @Operation(summary = "Supprimer un acquéreur")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        acquereurService.delete(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Acquéreur supprimé avec succès", null));
    }
}
