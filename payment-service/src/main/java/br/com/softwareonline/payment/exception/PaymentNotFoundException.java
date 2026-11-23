package br.com.softwareonline.payment.exception;

import org.springframework.http.HttpStatus;

public class PaymentNotFoundException extends PaymentException {
    public PaymentNotFoundException(String orderId) {
        super(HttpStatus.NOT_FOUND, "Pagamento não encontrado",
                "Nenhum pagamento para o pedido " + orderId, null);
    }
}
