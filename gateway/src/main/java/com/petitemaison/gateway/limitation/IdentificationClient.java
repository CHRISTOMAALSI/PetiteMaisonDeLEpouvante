package com.petitemaison.gateway.limitation;

import org.springframework.cloud.gateway.support.ipresolver.RemoteAddressResolver;
import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.web.server.ServerWebExchange;

import java.net.InetSocketAddress;
import java.security.Principal;
import java.util.Optional;

/**
 * Qui consomme le quota : l'utilisateur connecté (claim « sub » du jeton), sinon l'adresse IP.
 *
 * Derrière l'Ingress, l'adresse vue par la gateway est celle de l'Ingress : la vraie adresse
 * du client est dans X-Forwarded-For. On ne lit que les entrées ajoutées par nos propres proxys :
 * un client peut écrire ce qu'il veut dans cet en-tête pour se faire passer pour un autre.
 */
public class IdentificationClient {

    private final RemoteAddressResolver resolveur;

    public IdentificationClient(int proxysDeConfiance) {
        this.resolveur = proxysDeConfiance > 0
                ? XForwardedRemoteAddressResolver.maxTrustedIndex(proxysDeConfiance)
                : new RemoteAddressResolver() {
                };
    }

    public String cle(ServerWebExchange echange, Principal utilisateur) {
        if (utilisateur != null) {
            return "utilisateur:" + utilisateur.getName();
        }
        String ip = Optional.ofNullable(resolveur.resolve(echange))
                .map(InetSocketAddress::getAddress)
                .map(adresse -> adresse.getHostAddress())
                .orElse("inconnue");
        return "ip:" + ip;
    }
}
