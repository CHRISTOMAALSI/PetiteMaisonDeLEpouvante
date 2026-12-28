package com.petitemaison.commandes.service;

import com.petitemaison.commandes.dto.CommandeResponse;
import com.petitemaison.commandes.dto.PageResponse;
import com.petitemaison.commandes.evenement.CommandeCreee;
import com.petitemaison.commandes.evenement.Outbox;
import com.petitemaison.commandes.evenement.ReponseStock;
import com.petitemaison.commandes.exception.CommandeIntrouvableException;
import com.petitemaison.commandes.model.Commande;
import com.petitemaison.commandes.repository.CommandeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class CommandeService {

    public static final int TAILLE_PAR_DEFAUT = 20;
    public static final int TAILLE_MAX = 50;

    private final CommandeRepository repository;
    private final Outbox outbox;
    private final Clock horloge;

    public CommandeService(CommandeRepository repository, Outbox outbox, Clock horloge) {
        this.repository = repository;
        this.outbox = outbox;
        this.horloge = horloge;
    }

    /**
     * CA8.1 : le client est celui du jeton. Le produit n'est pas vérifié ici (pas d'appel au
     * catalogue, ADR 002) : un produit inexistant sera refusé par la saga.
     * CA8.4 : l'événement CommandeCreee est enregistré dans la même transaction (outbox).
     */
    @Transactional
    public CommandeResponse passer(UUID produitId, int quantite, String clientId) {
        Commande commande = repository.save(Commande.passer(clientId, produitId, quantite, maintenant()));
        outbox.commandeCreee(CommandeCreee.depuis(commande), commande.getDateCreation());
        return CommandeResponse.depuis(commande);
    }

    /** Effet d'une réponse du catalogue sur la commande. */
    public enum ResultatReponse { APPLIQUEE, DEJA_TRAITEE, INCONNUE }

    /**
     * Saga (US9) : StockReserve confirme la commande avec le nom et le prix du catalogue,
     * StockRefuse la refuse avec son motif. Une commande qui n'est plus en attente ne change
     * pas : une réponse reçue deux fois n'a d'effet qu'une fois (CA9.6).
     */
    @Transactional
    public ResultatReponse appliquer(ReponseStock reponse) {
        Optional<Commande> trouvee = repository.findById(reponse.commandeId());
        if (trouvee.isEmpty()) {
            return ResultatReponse.INCONNUE;
        }
        Commande commande = trouvee.get();
        boolean change = reponse.estReserve()
                ? commande.confirmer(reponse.nomProduit(), reponse.prixUnitaireCentimes(), maintenant())
                : commande.refuser(reponse.motif(), maintenant());
        return change ? ResultatReponse.APPLIQUEE : ResultatReponse.DEJA_TRAITEE;
    }

    /** CA10.1 : les commandes du client, les plus récentes d'abord. */
    @Transactional(readOnly = true)
    public PageResponse<CommandeResponse> mesCommandes(String clientId, int page, int taille) {
        PageRequest demande = PageRequest.of(Math.max(page, 0), Math.clamp(taille, 1, TAILLE_MAX));
        Page<Commande> resultat = repository.findByClientIdOrderByDateCreationDesc(clientId, demande);
        return new PageResponse<>(resultat.map(CommandeResponse::depuis).getContent(), resultat.getNumber(),
                resultat.getSize(), resultat.getTotalElements(), resultat.getTotalPages());
    }

    /** CA10.2 : la commande d'un autre membre est introuvable, comme une commande inexistante. */
    @Transactional(readOnly = true)
    public CommandeResponse consulter(UUID id, String clientId) {
        return repository.findByIdAndClientId(id, clientId)
                .map(CommandeResponse::depuis)
                .orElseThrow(() -> new CommandeIntrouvableException(id));
    }

    private Instant maintenant() {
        return Instant.now(horloge);
    }
}
