package com.petitemaison.gateway.limitation;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Limitation de débit (OWASP API4 : consommation de ressources non restreinte).
 *
 * Un seau de jetons par client : chaque requête routée vers un service consomme un jeton,
 * le seau se remplit à débit constant ; seau vide = 429 avec l'attente en secondes (Retry-After).
 *
 * Les seaux sont en mémoire de la gateway (une seule instance dans le prototype) ; ceux des
 * clients inactifs sont oubliés après 10 minutes. Avec plusieurs instances, ils seraient
 * à partager (Redis) : voir le plan de remédiation.
 */
@Component
public class LimitationDebitFilter implements GlobalFilter, Ordered {

    private static final String CORPS_429 = """
            {"type":"about:blank","title":"Too Many Requests","status":429,\
            "detail":"Trop de requêtes, réessayez dans quelques secondes"}""";

    private final LimitationProperties reglages;
    private final IdentificationClient identification;
    private final Cache<String, Bucket> seaux = Caffeine.newBuilder()
            .expireAfterAccess(Duration.ofMinutes(10))
            .maximumSize(100_000)
            .build();
    private final Counter refus;

    public LimitationDebitFilter(LimitationProperties reglages, MeterRegistry metriques) {
        this.reglages = reglages;
        this.identification = new IdentificationClient(reglages.proxysDeConfiance());
        // Nombre de 429 renvoyés : visible dans Grafana, base d'une alerte en cas d'attaque
        this.refus = Counter.builder("gateway.limitation.refus")
                .description("Requêtes refusées par la limitation de débit (429)")
                .register(metriques);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange echange, GatewayFilterChain chaine) {
        return echange.getPrincipal()
                .map(utilisateur -> identification.cle(echange, utilisateur))
                .switchIfEmpty(Mono.fromSupplier(() -> identification.cle(echange, (Principal) null)))
                .flatMap(cle -> {
                    ConsumptionProbe essai = seaux.get(cle, ignore -> nouveauSeau()).tryConsumeAndReturnRemaining(1);
                    if (essai.isConsumed()) {
                        echange.getResponse().getHeaders()
                                .set("X-RateLimit-Remaining", Long.toString(essai.getRemainingTokens()));
                        return chaine.filter(echange);
                    }
                    refus.increment();
                    return refuser(echange.getResponse(), essai.getNanosToWaitForRefill());
                });
    }

    private Bucket nouveauSeau() {
        return Bucket.builder()
                .addLimit(limite -> limite.capacity(reglages.capacite())
                        .refillGreedy(reglages.rechargeParSeconde(), Duration.ofSeconds(1)))
                .build();
    }

    private static Mono<Void> refuser(ServerHttpResponse reponse, long nanosAvantRecharge) {
        long secondes = Math.max(1, (long) Math.ceil(nanosAvantRecharge / (double) TimeUnit.SECONDS.toNanos(1)));
        reponse.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        reponse.getHeaders().set("Retry-After", Long.toString(secondes));
        reponse.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        DataBuffer corps = reponse.bufferFactory().wrap(CORPS_429.getBytes(StandardCharsets.UTF_8));
        return reponse.writeWith(Mono.just(corps));
    }

    /** Avant le routage, après la sécurité (qui est un filtre web, exécuté en amont). */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
