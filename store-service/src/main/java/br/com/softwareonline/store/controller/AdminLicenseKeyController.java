package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.config.OpenApiConfiguration;
import br.com.softwareonline.store.domain.LicenseKeyStatus;
import br.com.softwareonline.store.dto.admin.*;
import br.com.softwareonline.store.service.license.AdminLicenseKeyService;
import br.com.softwareonline.store.service.license.AwaitingStockService;
import br.com.softwareonline.store.service.license.LicenseKeyImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * License keys in the admin panel (SPEC §8.4). Role ADMIN (rule /api/admin/**, 401/404).
 * No endpoint returns a full key: the listing shows only the last 4 characters.
 */
@RestController
@RequestMapping("/api/admin/license-keys")
@Tag(name = "Admin: chaves de licença", description = "Estoque de chaves por produto (exige role ADMIN). Chaves sempre mascaradas")
@SecurityRequirement(name = OpenApiConfiguration.BEARER)
public class AdminLicenseKeyController {
    private final AdminLicenseKeyService service;
    private final LicenseKeyImportService importService;
    private final AwaitingStockService awaitingStock;

    public AdminLicenseKeyController(AdminLicenseKeyService service, LicenseKeyImportService importService, AwaitingStockService awaitingStock) {
        this.service = service;
        this.importService = importService;
        this.awaitingStock = awaitingStock;
    }

    @GetMapping
    @Operation(summary = "Chaves de um produto (paginado, mais novas primeiro), mascaradas, com status e pedido")
    public PageResponse<AdminLicenseKeyResponse> list(
            @Parameter(description = "Produto") @RequestParam UUID productId,
            @Parameter(description = "AVAILABLE, RESERVED, DELIVERED ou REVOKED; vazio = todos") @RequestParam(required = false) LicenseKeyStatus status,
            @Parameter(description = "Página, a partir de 0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Itens por página (1 a 100)") @RequestParam(defaultValue = "20") int size
    ) {
        return service.list(productId, status, page, size);
    }

    @GetMapping("/stock")
    @Operation(summary = "Estoque por produto: chaves disponíveis, reservadas, entregues e revogadas")
    public List<ProductStockResponse> stock() {
        return service.stock();
    }

    @PostMapping("/import")
    @Operation(summary = "Importa chaves em lote (uma por linha ou CSV). Depois atende os pedidos AWAITING_STOCK")
    @ApiResponse(responseCode = "200", description = "Resumo: importadas, duplicadas, inválidas (com o número das linhas)")
    @ApiResponse(responseCode = "404", description = "Produto inexistente ou excluído")
    @ApiResponse(responseCode = "409", description = "IMPORT_CONFLICT: outra importação das mesmas chaves terminou agora")
    public LicenseKeyImportResponse importKeys(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody LicenseKeyImportRequest request) {
        LicenseKeyImportResponse result = importService.importKeys(request.productId(), request.content(), UUID.fromString(jwt.getSubject()));
        // After the import COMMITTED (its own transaction): orders waiting for these keys are served now
        int fulfilled = result.imported() > 0 ? awaitingStock.fulfillWaitingOrders() : 0;
        return new LicenseKeyImportResponse(result.imported(), result.duplicates(), result.invalid(),
                result.duplicateLines(), result.invalidLines(), fulfilled);
    }

    @PostMapping("/{id}/revoke")
    @Operation(summary = "Revoga uma chave disponível (AVAILABLE -> REVOKED)")
    @ApiResponse(responseCode = "404", description = "Chave inexistente")
    @ApiResponse(responseCode = "409", description = "LICENSE_KEY_NOT_REVOCABLE: a chave não está disponível")
    public AdminLicenseKeyResponse revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.revoke(id, UUID.fromString(jwt.getSubject()));
    }
}
