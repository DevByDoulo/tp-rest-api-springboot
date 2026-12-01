package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import sn.isep.tprest.validation.Normalizer;

@Schema(description = "Identifiants de connexion")
public record LoginRequest(
        @Schema(example = "awa.diop@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "L'email est obligatoire")
        String email,

        @Schema(example = "Mot-de-passe-fictif-1", format = "password", accessMode = Schema.AccessMode.WRITE_ONLY,
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Le mot de passe est obligatoire")
        String password) {

    public LoginRequest {
        email = Normalizer.email(email);
        // password comparé tel quel au hachage BCrypt
    }

    @Override
    public String toString() {
        return "LoginRequest{email='" + email + "'}";
    }
}
