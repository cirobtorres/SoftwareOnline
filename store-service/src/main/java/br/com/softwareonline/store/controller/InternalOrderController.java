package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.dto.OrderSnapshotResponse;
import br.com.softwareonline.store.service.OrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Endpoint só para outros serviços (exige X-Internal-Api-Key, ver InternalApiKeyFilter). */
@RestController
@RequestMapping("/internal/orders")
public class InternalOrderController {
    private final OrderService service;

    public InternalOrderController(OrderService service) {
        this.service = service;
    }

    @GetMapping("/{orderId}")
    public OrderSnapshotResponse findSnapshot(@PathVariable UUID orderId) {
        return service.findSnapshot(orderId);
    }
}
