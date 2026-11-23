package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.dto.AddCartItemRequest;
import br.com.softwareonline.store.dto.CartResponse;
import br.com.softwareonline.store.dto.UpdateCartItemRequest;
import br.com.softwareonline.store.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/carts")
public class CartController {
    private final CartService service;

    public CartController(CartService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CartResponse create() {
        return service.create();
    }

    @GetMapping("/{cartId}")
    public CartResponse get(@PathVariable UUID cartId) {
        return service.get(cartId);
    }

    @PostMapping("/{cartId}/items")
    public CartResponse addItem(
            @PathVariable UUID cartId,
            @Valid @RequestBody AddCartItemRequest request
    ) {
        return service.addItem(cartId, request.productId(), request.quantity());
    }

    @PutMapping("/{cartId}/items/{productId}")
    public CartResponse changeQuantity(
            @PathVariable UUID cartId,
            @PathVariable UUID productId,
            @Valid @RequestBody UpdateCartItemRequest request
    ) {
        return service.changeQuantity(cartId, productId, request.quantity());
    }

    @DeleteMapping("/{cartId}/items/{productId}")
    public CartResponse removeItem(
            @PathVariable UUID cartId,
            @PathVariable UUID productId
    ) {
        return service.removeItem(cartId, productId);
    }
}
