package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.config.OpenApiConfiguration;
import br.com.softwareonline.store.domain.OrderStatus;
import br.com.softwareonline.store.dto.admin.AdminOrderDetailResponse;
import br.com.softwareonline.store.dto.admin.AdminOrderSummaryResponse;
import br.com.softwareonline.store.dto.admin.PageResponse;
import br.com.softwareonline.store.service.AdminOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

/** Vendas no painel, somente leitura (role ADMIN, regra /api/admin/**). */
@RestController
@RequestMapping("/api/admin/orders")
@Tag(name = "Admin: vendas", description = "Consulta de pedidos (exige role ADMIN)")
@SecurityRequirement(name = OpenApiConfiguration.BEARER)
public class AdminOrderController {
    private final AdminOrderService service;

    public AdminOrderController(AdminOrderService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista vendas, mais recentes primeiro, com total de elementos")
    @ApiResponse(responseCode = "400", description = "Status desconhecido ou período invertido")
    public PageResponse<AdminOrderSummaryResponse> list(
            @Parameter(description = "Status do pedido; vazio = todos") @RequestParam(required = false) OrderStatus status,
            @Parameter(description = "Primeiro dia (AAAA-MM-DD, inclusive, horário de Brasília)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Último dia (AAAA-MM-DD, inclusive, horário de Brasília)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "Página, a partir de 0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Itens por página (1 a 100)") @RequestParam(defaultValue = "20") int size
    ) {
        return service.list(status, from, to, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhe da venda: itens (snapshot da compra), comprador e status do pagamento conhecido pelo store")
    @ApiResponse(responseCode = "404", description = "Pedido inexistente")
    public AdminOrderDetailResponse get(@PathVariable UUID id) {
        return service.get(id);
    }
}
