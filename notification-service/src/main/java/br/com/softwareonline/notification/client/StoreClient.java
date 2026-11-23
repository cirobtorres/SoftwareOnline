package br.com.softwareonline.notification.client;

import br.com.softwareonline.notification.dto.OrderLicenses;

import java.util.Optional;

public interface StoreClient {

    /**
     * Fetches the license keys of a paid order.
     *
     * @return empty if the order does not exist or is not paid (nothing should be delivered)
     * @throws br.com.softwareonline.notification.exception.StoreUnavailableException on any other failure
     */
    Optional<OrderLicenses> findLicenses(String orderId);
}
