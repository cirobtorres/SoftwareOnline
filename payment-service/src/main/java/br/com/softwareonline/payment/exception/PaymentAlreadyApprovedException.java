package br.com.softwareonline.payment.exception;

import org.springframework.http.HttpStatus;

public class PaymentAlreadyApprovedException extends PaymentException {
    public PaymentAlreadyApprovedException(String orderId) {
        super(HttpStatus.CONFLICT, "Pedido já pago",
                "O pedido " + orderId + " já possui um pagamento aprovado", null);
    }
}
