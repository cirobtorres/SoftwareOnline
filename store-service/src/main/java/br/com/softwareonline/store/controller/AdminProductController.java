package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.config.OpenApiConfiguration;
import br.com.softwareonline.store.dto.admin.AdminProductResponse;
import br.com.softwareonline.store.dto.admin.PageResponse;
import br.com.softwareonline.store.dto.admin.ProductRequest;
import br.com.softwareonline.store.service.AdminProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.UUID;

/**
 * Produtos no painel. Protegido pela regra /api/admin/** (role ADMIN) da configuração de
 * segurança; sem token / token inválido / sem role seguem a regra 401/404 da Fase 1.
 */
@RestController
@RequestMapping("/api/admin/products")
@Tag(name = "Admin: produtos", description = "Cadastro de produtos (exige role ADMIN)")
@SecurityRequirement(name = OpenApiConfiguration.BEARER)
public class AdminProductController {
    private final AdminProductService service;

    public AdminProductController(AdminProductService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lista produtos (paginado, ordem alfabética). Excluídos não aparecem")
    public PageResponse<AdminProductResponse> list(
            @Parameter(description = "Parte do nome ou do slug") @RequestParam(required = false) String q,
            @Parameter(description = "true = no catálogo, false = fora do catálogo; vazio = todos")
            @RequestParam(required = false) Boolean active,
            @Parameter(description = "Página, a partir de 0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Itens por página (1 a 100)") @RequestParam(defaultValue = "20") int size
    ) {
        return service.list(q, active, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhe de um produto")
    @ApiResponse(responseCode = "404", description = "Produto inexistente ou excluído")
    public AdminProductResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(summary = "Cria um produto (entra ativo no catálogo)")
    @ApiResponse(responseCode = "201", description = "Criado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos (campo -> mensagem em \"errors\")")
    @ApiResponse(responseCode = "409", description = "Slug já usado por outro produto não excluído")
    public ResponseEntity<AdminProductResponse> create(@Valid @RequestBody ProductRequest request) {
        AdminProductResponse created = service.create(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri())
                .body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita um produto. Pedidos já feitos mantêm o nome e o preço da compra")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Produto inexistente ou excluído")
    @ApiResponse(responseCode = "409", description = "Slug já usado por outro produto não excluído")
    public AdminProductResponse update(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Exclui um produto (soft delete): sai do catálogo; pedidos antigos continuam com ele")
    @ApiResponse(responseCode = "204", description = "Excluído")
    @ApiResponse(responseCode = "404", description = "Produto inexistente ou já excluído")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
