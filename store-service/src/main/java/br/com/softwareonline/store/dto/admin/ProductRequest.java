package br.com.softwareonline.store.dto.admin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Criação e edição de produto pelo painel (mesmo corpo para POST e PUT). */
public record ProductRequest(
        @Schema(description = "Identificador na URL: letras minúsculas, números e hífens", example = "autocad-2026")
        @NotBlank(message = "Informe o slug.")
        @Size(max = 100, message = "O slug pode ter no máximo 100 caracteres.")
        @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$",
                message = "Use só letras minúsculas, números e hífens (ex.: autocad-2026).")
        String slug,

        @Schema(example = "AutoCAD 2026")
        @NotBlank(message = "Informe o nome.")
        @Size(max = 256, message = "O nome pode ter no máximo 256 caracteres.")
        String name,

        @Size(max = 2000, message = "A descrição pode ter no máximo 2000 caracteres.")
        String description,

        @Schema(example = "299.90")
        @NotNull(message = "Informe o preço.")
        @DecimalMin(value = "0.01", message = "O preço deve ser maior que zero.")
        @DecimalMax(value = "9999999999.99", message = "Preço acima do limite.")
        @Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais.")
        BigDecimal price,

        @Schema(example = "https://cdn.exemplo.com/autocad.png")
        @Size(max = 500, message = "A URL da imagem pode ter no máximo 500 caracteres.")
        @Pattern(regexp = "^https?://\\S+$", message = "Informe uma URL começando com http:// ou https://.")
        String imageUrl
) {
    /** Espaços nas pontas e textos vazios viram null onde o campo é opcional. */
    public ProductRequest normalized() {
        return new ProductRequest(
                slug == null ? null : slug.trim(),
                name == null ? null : name.trim(),
                blankToNull(description),
                price,
                blankToNull(imageUrl));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
