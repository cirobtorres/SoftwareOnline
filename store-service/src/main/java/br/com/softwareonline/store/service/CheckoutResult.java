package br.com.softwareonline.store.service;

public record CheckoutResult(
        OrderRef order,
        String checkoutUrl
) {
    public boolean created() {
        return order.created();
    }
}
