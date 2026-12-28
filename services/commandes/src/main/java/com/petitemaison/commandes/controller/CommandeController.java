package com.petitemaison.commandes.controller;

import com.petitemaison.commandes.dto.CommandeRequest;
import com.petitemaison.commandes.dto.CommandeResponse;
import com.petitemaison.commandes.dto.PageResponse;
import com.petitemaison.commandes.service.CommandeService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

/**
 * API des commandes, réservée aux membres (SecurityConfig). Le client est toujours celui du jeton.
 */
@RestController
@RequestMapping("/commandes")
public class CommandeController {

    private final CommandeService service;

    public CommandeController(CommandeService service) {
        this.service = service;
    }

    /**
     * 202 Accepted : la commande est enregistrée mais pas encore confirmée (saga en cours).
     * Location indique où suivre son statut.
     */
    @PostMapping
    public ResponseEntity<CommandeResponse> passer(@Valid @RequestBody CommandeRequest demande,
                                                   @AuthenticationPrincipal Jwt jwt) {
        CommandeResponse commande = service.passer(demande.produitId(), demande.quantite(), jwt.getSubject());
        URI suivi = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(commande.id()).toUri();
        return ResponseEntity.accepted().location(suivi).body(commande);
    }

    @GetMapping("/mes-commandes")
    public PageResponse<CommandeResponse> mesCommandes(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + CommandeService.TAILLE_PAR_DEFAUT) int taille,
            @AuthenticationPrincipal Jwt jwt) {
        return service.mesCommandes(jwt.getSubject(), page, taille);
    }

    @GetMapping("/{id}")
    public CommandeResponse consulter(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.consulter(id, jwt.getSubject());
    }
}
