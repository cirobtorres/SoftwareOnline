package br.com.softwareonline.store.dto.admin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Batch import: one key per line, or CSV (first column; optional header "chave"/"key"). */
public record LicenseKeyImportRequest(
        @NotNull(message = "Escolha o produto.") UUID productId,
        @Schema(description = "Uma chave por linha, ou CSV (primeira coluna)", example = "AAAA-BBBB-CCCC-DDDD\nEEEE-FFFF-GGGG-HHHH")
        @NotBlank(message = "Cole as chaves ou escolha um arquivo.")
        @Size(max = 1_000_000, message = "Conteúdo grande demais (máximo de 1 MB por importação).")
        String content
) {
    @Override
    public String toString() {
        return "LicenseKeyImportRequest[product=" + productId + ", content=***]";
    }
}
