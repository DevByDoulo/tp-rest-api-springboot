package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import sn.isep.tprest.validation.MaxTwoDecimals;
import sn.isep.tprest.validation.Normalizer;

import java.math.BigDecimal;

/** Corps de création (POST) et de modification (PUT) d'un produit. */
@Schema(description = "Données d'un produit (création et modification)")
public record ProductRequest(
        @Schema(example = "Clavier", requiredMode = Schema.RequiredMode.REQUIRED,
                description = "2 à 100 caractères après suppression des espaces aux extrémités")
        @NotBlank(message = "Le nom est obligatoire")
        @Size(min = 2, max = 100, message = "Le nom doit contenir entre 2 et 100 caractères")
        String name,

        @Schema(example = "Clavier mécanique AZERTY", nullable = true,
                description = "Facultative, 1000 caractères max (jamais tronquée)")
        @Size(max = 1000, message = "La description doit contenir au plus 1000 caractères")
        String description,

        @Schema(example = "12.34", requiredMode = Schema.RequiredMode.REQUIRED, type = "number",
                description = "Strictement positif, point décimal, au plus deux décimales (1.230 refusé)")
        @NotNull(message = "Le prix est obligatoire")
        @Positive(message = "Le prix doit être strictement positif")
        @MaxTwoDecimals
        @DecimalMax(value = "9999999999.99", message = "Le prix doit être inférieur ou égal à 9999999999.99")
        BigDecimal price) {

    public ProductRequest {
        name = Normalizer.trim(name);
    }
}
