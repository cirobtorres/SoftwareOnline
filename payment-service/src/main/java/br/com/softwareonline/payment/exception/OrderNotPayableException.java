package br.com.softwareonline.payment.exception;

import org.springframework.http.HttpStatus;

public class OrderNotPayableException extends PaymentException {
    public OrderNotPayableException(String orderId, String status) {
        super(HttpStatus.CONFLICT, "Pedido não pode ser pago",
                "O pedido " + orderId + " não está aguardando pagamento (status " + status + ")", null);
    }
}
