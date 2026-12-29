package com.petitemaison.troc.controller;

import com.petitemaison.troc.dto.AnnonceRequest;
import com.petitemaison.troc.dto.AnnonceResponse;
import com.petitemaison.troc.dto.CategorieResponse;
import com.petitemaison.troc.dto.MonAnnonceResponse;
import com.petitemaison.troc.dto.PageResponse;
import com.petitemaison.troc.dto.RetraitRequest;
import com.petitemaison.troc.model.Categorie;
import com.petitemaison.troc.model.ImageAnnonce;
import com.petitemaison.troc.service.AnnonceService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * API du troc. Les droits (public, MEMBRE, MODERATEUR) sont posés dans SecurityConfig.
 */
@RestController
@RequestMapping("/troc")
public class AnnonceController {

    private static final CacheControl CACHE_PHOTO = CacheControl.maxAge(Duration.ofHours(1)).cachePublic();

    private final AnnonceService service;

    public AnnonceController(AnnonceService service) {
        this.service = service;
    }

    @GetMapping("/categories")
    public List<CategorieResponse> categories() {
        return Arrays.stream(Categorie.values()).map(CategorieResponse::depuis).toList();
    }

    @GetMapping("/annonces")
    public PageResponse<AnnonceResponse> lister(
            @RequestParam(required = false) Categorie categorie,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + AnnonceService.TAILLE_PAR_DEFAUT) int taille) {
        return service.lister(categorie, page, taille);
    }

    @GetMapping("/annonces/{id}")
    public AnnonceResponse consulter(@PathVariable UUID id) {
        return service.consulter(id);
    }

    @PostMapping("/annonces")
    public ResponseEntity<AnnonceResponse> publier(@Valid @RequestBody AnnonceRequest demande,
                                                   @AuthenticationPrincipal Jwt jwt) {
        AnnonceResponse annonce = service.publier(demande, jwt.getSubject(), pseudo(jwt));
        URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(annonce.id()).toUri();
        return ResponseEntity.created(emplacement).body(annonce);
    }

    @PostMapping("/annonces/{id}/retrait")
    public ResponseEntity<Void> retirer(@PathVariable UUID id, @Valid @RequestBody RetraitRequest demande,
                                        @AuthenticationPrincipal Jwt jwt) {
        service.retirer(id, demande.motif(), jwt.getSubject());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/mes-annonces")
    public PageResponse<MonAnnonceResponse> mesAnnonces(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + AnnonceService.TAILLE_PAR_DEFAUT) int taille,
            @AuthenticationPrincipal Jwt jwt) {
        return service.mesAnnonces(jwt.getSubject(), page, taille);
    }

    @PostMapping("/annonces/{id}/cloture")
    public ResponseEntity<Void> cloturer(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        service.cloturer(id, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }

    /** US13 : photo de l'annonce, envoyée par son auteur (partie « photo » du formulaire). */
    @PutMapping(path = "/annonces/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AnnonceResponse changerPhoto(@PathVariable UUID id, @RequestPart("photo") MultipartFile photo,
                                        @AuthenticationPrincipal Jwt jwt) throws IOException {
        return service.changerPhoto(id, jwt.getSubject(), photo.getBytes());
    }

    /**
     * Photo d'une annonce publiée. Cache d'une heure seulement, contrairement aux images du
     * catalogue : une photo retirée par la modération doit vite disparaître des navigateurs.
     */
    @GetMapping("/images/{imageId}")
    public ResponseEntity<byte[]> photo(@PathVariable UUID imageId) {
        ImageAnnonce photo = service.photo(imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.getTypeContenu()))
                .contentLength(photo.getTaille())
                .cacheControl(CACHE_PHOTO)
                .body(photo.getContenu());
    }

    /** Pseudo affiché : preferred_username de Keycloak (jamais l'identifiant interne). */
    private static String pseudo(Jwt jwt) {
        String pseudo = jwt.getClaimAsString("preferred_username");
        return pseudo == null || pseudo.isBlank() ? "anonyme" : pseudo;
    }
}
