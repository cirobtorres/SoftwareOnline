package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.dto.OrderResponse;
import br.com.softwareonline.store.service.OrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @GetMapping("/{publicToken}")
    public OrderResponse findByPublicToken(@PathVariable UUID publicToken) {
        return service.findByPublicToken(publicToken);
    }
}
