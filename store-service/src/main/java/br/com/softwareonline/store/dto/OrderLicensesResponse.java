package br.com.softwareonline.store.dto;

import java.util.List;

/**
 * Response of the INTERNAL endpoint GET /internal/orders/{orderId}/licenses, used only by the
 * notification-service. License keys travel over this authenticated call and never through RabbitMQ.
 * Field names must match notification-service/dto/OrderLicenses.
 */
public record OrderLicensesResponse(
        String orderId,
        List<Item> items
) {
    public record Item(
            String productId,
            String title,
            int quantity,
            List<String> keys
    ) {}
}
