package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.validation.Normalizer;
import sn.isep.tprest.validation.ValidPassword;

@Schema(description = "Création d'un utilisateur par un ADMIN, avec son rôle")
public record CreateUserRequest(
        @Schema(example = "Moussa Ndiaye", requiredMode = Schema.RequiredMode.REQUIRED,
                description = "2 à 100 caractères après suppression des espaces aux extrémités")
        @NotBlank(message = "Le nom est obligatoire")
        @Size(min = 2, max = 100, message = "Le nom doit contenir entre 2 et 100 caractères")
        String name,

        @Schema(example = "moussa.ndiaye@example.com", requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Email unique, normalisé, 254 caractères max")
        @NotBlank(message = "L'email est obligatoire")
        @Size(max = 254, message = "L'email doit contenir au plus 254 caractères")
        @Email(regexp = EmailRules.REGEXP, message = "Le format de l'email est invalide")
        String email,

        @Schema(example = "Mot-de-passe-fictif-2", format = "password", accessMode = Schema.AccessMode.WRITE_ONLY,
                requiredMode = Schema.RequiredMode.REQUIRED, description = "8 à 72 caractères")
        @NotNull(message = "Le mot de passe est obligatoire")
        @ValidPassword
        String password,

        @Schema(example = "USER", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Le rôle est obligatoire (USER ou ADMIN)")
        Role role) {

    public CreateUserRequest {
        name = Normalizer.trim(name);
        email = Normalizer.email(email);
    }

    @Override
    public String toString() {
        return "CreateUserRequest{email='" + email + "', role=" + role + '}';
    }
}
