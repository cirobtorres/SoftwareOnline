package br.com.softwareonline.notification.client;

import java.util.Collection;

public interface StoreClient {

    /**
     * Tells the store the e-mail with these keys went out: RESERVED -> DELIVERED
     * (POST /internal/orders/{orderId}/licenses/delivered). Idempotent on the store side.
     *
     * @throws br.com.softwareonline.notification.exception.StoreUnavailableException on failure (the event is retried)
     */
    void markDelivered(String orderId, Collection<String> licenseKeyIds);
}
