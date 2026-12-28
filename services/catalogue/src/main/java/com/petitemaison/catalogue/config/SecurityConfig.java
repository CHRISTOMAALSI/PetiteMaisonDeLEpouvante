package com.petitemaison.catalogue.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

/**
 * Le service revérifie lui-même chaque JWT, même derrière la gateway
 * (défense en profondeur) : s'il est joint directement, il reste protégé.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // CSRF désactivé volontairement : API sans état, sans cookie de session ;
                // le token est envoyé dans l'en-tête Authorization (un site tiers ne peut pas
                // l'ajouter à une requête), donc pas d'exposition au CSRF.
                // Alerte CodeQL « Disabled Spring CSRF protection » = faux positif pour ce cas.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Pas de CORS ici : le navigateur ne parle qu'à la gateway, qui le gère.
                .authorizeHttpRequests(auth -> auth
                        // Santé et métriques : servies uniquement sur le port technique
                        .requestMatchers(HttpMethod.GET, "/actuator/health/**", "/actuator/prometheus").permitAll()
                        // US6 : le catalogue et les images sont consultables sans compte
                        .requestMatchers(HttpMethod.GET, "/catalogue/categories", "/catalogue/produits",
                                "/catalogue/produits/*", "/catalogue/images/*").permitAll()
                        // US7 : créer un produit, régler son stock et changer son image
                        .requestMatchers(HttpMethod.POST, "/catalogue/produits").hasRole("GESTIONNAIRE")
                        .requestMatchers(HttpMethod.PUT, "/catalogue/produits/*/stock",
                                "/catalogue/produits/*/image").hasRole("GESTIONNAIRE")
                        // Tout le reste est fermé
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    /**
     * Décodeur JWT : signature (clés publiques de Keycloak), dates, émetteur
     * ET audience. Sans contrôle d'audience, un token émis par le même Keycloak
     * pour une autre application serait accepté ici.
     */
    @Bean
    JwtDecoder jwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String emetteur,
            @Value("${petitemaison.securite.audience}") String audience) {
        NimbusJwtDecoder decodeur = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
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

    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRoleConverter());
        return converter;
    }
}
