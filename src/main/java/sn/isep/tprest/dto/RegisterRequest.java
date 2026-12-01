package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import sn.isep.tprest.validation.Normalizer;
import sn.isep.tprest.validation.ValidPassword;

/**
 * Inscription publique. Le rôle n'est pas accepté : sa présence dans le JSON produit 400
 * (propriété inconnue) et aucun compte n'est créé. Le serveur attribue USER.
 */
@Schema(description = "Inscription publique d'un compte USER (le champ role est refusé)")
public record RegisterRequest(
        @Schema(description = "Nom, 2 à 100 caractères après suppression des espaces aux extrémités",
                example = "Awa Diop", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Le nom est obligatoire")
        @Size(min = 2, max = 100, message = "Le nom doit contenir entre 2 et 100 caractères")
        String name,

        @Schema(description = "Email unique, normalisé (espaces retirés, minuscules), 254 caractères max",
                example = "awa.diop@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "L'email est obligatoire")
        @Size(max = 254, message = "L'email doit contenir au plus 254 caractères")
        @Email(regexp = EmailRules.REGEXP, message = "Le format de l'email est invalide")
        String email,

        @Schema(description = "Mot de passe, 8 à 72 caractères, conservé tel quel (espaces compris)",
                example = "Mot-de-passe-fictif-1", format = "password",
                accessMode = Schema.AccessMode.WRITE_ONLY, requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Le mot de passe est obligatoire")
        @ValidPassword
        String password) {

    public RegisterRequest {
        name = Normalizer.trim(name);
        email = Normalizer.email(email);
        // password : jamais modifié
    }

    @Override
    public String toString() {
        return "RegisterRequest{email='" + email + "'}";
    }
}
