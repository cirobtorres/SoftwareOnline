package br.com.softwareonline.payment.controller;

import br.com.softwareonline.payment.dto.CheckoutRequest;
import br.com.softwareonline.payment.dto.CheckoutResponse;
import br.com.softwareonline.payment.dto.PaymentResponse;
import br.com.softwareonline.payment.exception.PaymentNotFoundException;
import br.com.softwareonline.payment.repository.PaymentRepository;
import br.com.softwareonline.payment.service.CheckoutResult;
import br.com.softwareonline.payment.service.CheckoutService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final CheckoutService checkoutService;
    private final PaymentRepository repository;

    public PaymentController(
            CheckoutService checkoutService,
            PaymentRepository repository
    ) {
        this.checkoutService = checkoutService;
        this.repository = repository;
    }

    @PostMapping
    public ResponseEntity<CheckoutResponse> createCheckout(
            @Valid @RequestBody CheckoutRequest request
    ) {
        CheckoutResult result = checkoutService.createCheckout(request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(CheckoutResponse.from(result.payment()));
    }

    @GetMapping("/{orderId}")
    public PaymentResponse findByOrderId(
            @PathVariable String orderId
    ) {
        return repository.findByOrderId(orderId)
                .map(PaymentResponse::from)
                .orElseThrow(() -> new PaymentNotFoundException(orderId));
    }
}
