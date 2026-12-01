package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "JWT émis après une connexion réussie")
public record LoginResponse(
        @Schema(description = "JWT signé HS256 à coller dans Authorize (sans le préfixe Bearer)",
                example = "eyJhbGciOiJIUzI1NiJ9.<payload>.<signature>")
        String accessToken,
        @Schema(example = "Bearer")
        String tokenType,
        @Schema(description = "Durée de validité en secondes", example = "900")
        long expiresIn) {

    public static LoginResponse bearer(String token, long expiresIn) {
        return new LoginResponse(token, "Bearer", expiresIn);
    }

    @Override
    public String toString() {
        return "LoginResponse{tokenType=Bearer, expiresIn=" + expiresIn + '}';
    }
}
