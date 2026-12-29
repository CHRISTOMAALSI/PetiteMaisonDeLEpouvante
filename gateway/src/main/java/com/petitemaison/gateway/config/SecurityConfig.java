package com.petitemaison.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.time.Duration;
import java.util.List;

/**
 * Premier contrôle de toute requête entrante :
 * - CORS : seul le front autorisé peut appeler l'API depuis un navigateur ;
 * - JWT : toute route non publique exige un jeton Keycloak valide, destiné à notre API.
 * Les services revérifient le jeton et contrôlent les rôles (défense en profondeur).
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        http
                // CSRF désactivé volontairement : l'API n'utilise pas de cookie de session,
                // le jeton est envoyé dans l'en-tête Authorization (un site tiers ne peut pas
                // l'ajouter à une requête), donc pas d'exposition au CSRF.
                // Alerte CodeQL « Disabled Spring CSRF protection » = faux positif pour ce cas.
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                // Le CORS est traité avant l'authentification, sinon les requêtes
                // « preflight » du navigateur (sans jeton) seraient rejetées.
                .cors(Customizer.withDefaults())
                .authorizeExchange(exchange -> exchange
                        // Santé et métriques : servies uniquement sur le port technique
                        .pathMatchers(HttpMethod.GET, "/actuator/health/**", "/actuator/prometheus").permitAll()
                        // US1 et US13 : les annonces et leurs photos sont consultables sans compte
                        .pathMatchers(HttpMethod.GET, "/api/troc/categories", "/api/troc/annonces",
                                "/api/troc/annonces/*", "/api/troc/images/*").permitAll()
                        // US6 : la boutique (produits, catégories, photos) est consultable sans compte
                        .pathMatchers(HttpMethod.GET, "/api/catalogue/categories", "/api/catalogue/produits",
                                "/api/catalogue/produits/*", "/api/catalogue/images/*").permitAll()
                        // Le reste de l'API (publication, modération, notifications, commandes, gestion de la
                        // boutique) exige un jeton ;
                        // les rôles sont vérifiés par chaque service
                        .pathMatchers("/api/**").authenticated()
                        .anyExchange().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()));
        return http.build();
    }

    /**
     * Décodeur JWT : signature (clés publiques de Keycloak), dates, émetteur ET audience.
     * Mêmes règles que les services : un jeton émis pour une autre application est refusé dès l'entrée.
     */
    @Bean
    ReactiveJwtDecoder jwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String emetteur,
            @Value("${petitemaison.securite.audience}") String audience) {
        NimbusReactiveJwtDecoder decodeur = NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build();
        decodeur.setJwtValidator(validateur(emetteur, audience));
        return decodeur;
    }

    /** Règles de validation d'un JWT, testables sans Keycloak. */
    public static OAuth2TokenValidator<Jwt> validateur(String emetteur, String audience) {
        OAuth2TokenValidator<Jwt> audienceAttendue = new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                aud -> aud != null && aud.contains(audience));
        return new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(emetteur),
                audienceAttendue);
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${petitemaison.cors.origines-autorisees}") List<String> origines) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origines);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept-Language"));
        // Le front peut lire ces en-têtes (adresse de l'annonce créée, attente après un 429)
        config.setExposedHeaders(List.of("Location", "Retry-After"));
        // Le jeton voyage dans l'en-tête Authorization, pas dans un cookie
        config.setAllowCredentials(false);
        config.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
