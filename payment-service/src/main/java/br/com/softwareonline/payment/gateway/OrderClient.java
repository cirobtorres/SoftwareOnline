package br.com.softwareonline.payment.gateway;

import br.com.softwareonline.payment.dto.OrderSnapshot;

public interface OrderClient {
    OrderSnapshot findById(String orderId);
}
