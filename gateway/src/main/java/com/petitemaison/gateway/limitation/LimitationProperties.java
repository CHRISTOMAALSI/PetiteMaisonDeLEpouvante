package com.petitemaison.gateway.limitation;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Réglages de la limitation de débit (préfixe petitemaison.limitation).
 *
 * @param capacite           rafale maximale (taille du seau)
 * @param rechargeParSeconde débit soutenu (jetons rendus chaque seconde)
 * @param proxysDeConfiance  nombre de proxys devant la gateway dont on croit l'en-tête X-Forwarded-For
 */
@Validated
@ConfigurationProperties("petitemaison.limitation")
public record LimitationProperties(
        @Min(1) int capacite,
        @Min(1) int rechargeParSeconde,
        @PositiveOrZero int proxysDeConfiance
) {
}
