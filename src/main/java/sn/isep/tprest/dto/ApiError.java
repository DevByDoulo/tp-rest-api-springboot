package sn.isep.tprest.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Map;

/** Format commun de toutes les erreurs (API, conversions, Spring Security). */
@Schema(description = "Erreur JSON commune")
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(
        @Schema(example = "400") int status,
        @Schema(example = "Données invalides") String message,
        @Schema(description = "Erreurs par champ, lorsqu'il y en a",
                example = "{\"price\":\"Le prix doit être strictement positif\"}")
        Map<String, String> errors,
        @Schema(example = "/api/products") String path,
        @Schema(example = "2026-12-01T10:15:30Z") Instant timestamp) {

    public static ApiError of(int status, String message, String path) {
        return new ApiError(status, message, Map.of(), path, Instant.now());
    }

    public static ApiError of(int status, String message, Map<String, String> errors, String path) {
        return new ApiError(status, message, errors, path, Instant.now());
    }
}
