package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.isep.tprest.entity.Product;

import java.math.BigDecimal;

@Schema(description = "Produit")
public record ProductResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Clavier") String name,
        @Schema(example = "Clavier mécanique AZERTY") String description,
        @Schema(example = "12.34", type = "number") BigDecimal price) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getDescription(), product.getPrice());
    }
}
