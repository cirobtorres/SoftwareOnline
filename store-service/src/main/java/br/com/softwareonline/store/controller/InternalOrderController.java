package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.dto.LicensesDeliveredRequest;
import br.com.softwareonline.store.dto.OrderSnapshotResponse;
import br.com.softwareonline.store.service.OrderService;
import br.com.softwareonline.store.service.license.AdminLicenseKeyService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Endpoint só para outros serviços (exige X-Internal-Api-Key, ver InternalApiKeyFilter). */
@RestController
@RequestMapping("/internal/orders")
public class InternalOrderController {
    private final OrderService service;
    private final AdminLicenseKeyService licenseKeys;

    public InternalOrderController(OrderService service, AdminLicenseKeyService licenseKeys) {
        this.service = service;
        this.licenseKeys = licenseKeys;
    }

    @GetMapping("/{orderId}")
    public OrderSnapshotResponse findSnapshot(@PathVariable UUID orderId) {
        return service.findSnapshot(orderId);
    }

    /**
     * notification-service, after the e-mail with the keys went out: RESERVED -> DELIVERED.
     * Idempotent (a retried callback changes nothing). Always 204.
     */
    @PostMapping("/{orderId}/licenses/delivered")
    public ResponseEntity<Void> licensesDelivered(@PathVariable UUID orderId, @Valid @RequestBody LicensesDeliveredRequest request) {
        licenseKeys.markDelivered(orderId, request.licenseKeyIds());
        return ResponseEntity.noContent().build();
    }
}
