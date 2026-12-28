package com.petitemaison.catalogue.controller;

import com.petitemaison.catalogue.dto.CategorieResponse;
import com.petitemaison.catalogue.dto.PageResponse;
import com.petitemaison.catalogue.dto.ProduitRequest;
import com.petitemaison.catalogue.dto.ProduitResponse;
import com.petitemaison.catalogue.dto.StockRequest;
import com.petitemaison.catalogue.model.Categorie;
import com.petitemaison.catalogue.model.ImageProduit;
import com.petitemaison.catalogue.service.ProduitService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
 * API du catalogue. Les droits (public, GESTIONNAIRE) sont posés dans SecurityConfig.
 */
@RestController
@RequestMapping("/catalogue")
public class ProduitController {

    /** Une image ne change jamais (nouvelle photo = nouvel identifiant) : cache d'un an. */
    private static final CacheControl CACHE_IMMUABLE = CacheControl.maxAge(Duration.ofDays(365))
            .cachePublic().immutable();

    private final ProduitService service;

    public ProduitController(ProduitService service) {
        this.service = service;
    }

    @GetMapping("/categories")
    public List<CategorieResponse> categories() {
        return Arrays.stream(Categorie.values()).map(CategorieResponse::depuis).toList();
    }

    @GetMapping("/produits")
    public PageResponse<ProduitResponse> lister(
            @RequestParam(required = false) Categorie categorie,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + ProduitService.TAILLE_PAR_DEFAUT) int taille) {
        return service.lister(categorie, page, taille);
    }

    @GetMapping("/produits/{id}")
    public ProduitResponse consulter(@PathVariable UUID id) {
        return service.consulter(id);
    }

    @PostMapping("/produits")
    public ResponseEntity<ProduitResponse> creer(@Valid @RequestBody ProduitRequest demande) {
        ProduitResponse produit = service.creer(demande);
        URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(produit.id()).toUri();
        return ResponseEntity.created(emplacement).body(produit);
    }

    @PutMapping("/produits/{id}/stock")
    public ProduitResponse reglerStock(@PathVariable UUID id, @Valid @RequestBody StockRequest demande) {
        return service.reglerStock(id, demande.stock());
    }

    @PutMapping(path = "/produits/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProduitResponse changerImage(@PathVariable UUID id, @RequestPart("image") MultipartFile image)
            throws IOException {
        return service.changerImage(id, image.getBytes());
    }

    @GetMapping("/images/{imageId}")
    public ResponseEntity<byte[]> image(@PathVariable UUID imageId) {
        ImageProduit image = service.image(imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getTypeContenu()))
                .contentLength(image.getTaille())
                .cacheControl(CACHE_IMMUABLE)
                .body(image.getContenu());
    }
}
