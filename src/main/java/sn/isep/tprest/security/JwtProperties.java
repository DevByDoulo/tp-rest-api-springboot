package sn.isep.tprest.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration JWT externalisée (JWT_SECRET_BASE64, JWT_TTL_SECONDS). Aucune valeur de secours :
 * si la clé manque, le démarrage échoue.
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        @NotBlank(message = "JWT_SECRET_BASE64 est obligatoire") String secretBase64,
        @Positive(message = "JWT_TTL_SECONDS doit être strictement positif") long ttlSeconds) {

    @Override
    public String toString() {
        return "JwtProperties{secretBase64=****, ttlSeconds=" + ttlSeconds + '}';
    }
}
