package sn.isep.tprest.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Documentation OpenAPI. Le schéma bearerAuth (HTTP, bearer, JWT) est associé aux opérations protégées
 * par @SecurityRequirement sur les contrôleurs ; l'inscription et la connexion n'en ont pas (publiques).
 * Dans Authorize, coller le JWT seul : Swagger ajoute le préfixe "Bearer ".
 */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "TP API REST sécurisée - Produits et utilisateurs",
        version = "1.0.0",
        description = """
                API JSON Spring Boot / PostgreSQL. Authentification par email et mot de passe,
                puis JWT HS256 (15 minutes dans le profil tp) envoyé dans l'en-tête Authorization: Bearer <token>.
                Rôles : USER (lecture des produits) et ADMIN (gestion des produits et des utilisateurs).
                Erreurs au format {status, message, errors?, path, timestamp}."""))
@SecurityScheme(name = OpenApiConfig.BEARER_AUTH, type = SecuritySchemeType.HTTP, scheme = "bearer",
        bearerFormat = "JWT", description = "Coller uniquement le JWT (accessToken), sans le préfixe Bearer")
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";
}
