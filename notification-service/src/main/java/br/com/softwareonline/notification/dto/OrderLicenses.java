package br.com.softwareonline.notification.dto;

import java.util.List;

/** Response of the store-service endpoint GET /internal/orders/{orderId}/licenses. */
public record OrderLicenses(
        String orderId,
        List<Item> items
) {
    public record Item(
            String productId,
            String title,
            int quantity,
            List<String> keys
    ) {}

    /** True when every purchased unit has its key. */
    public boolean isComplete() {
        return items != null
                && !items.isEmpty()
                && items.stream().allMatch(item -> item.keys() != null && item.keys().size() == item.quantity());
    }
}
