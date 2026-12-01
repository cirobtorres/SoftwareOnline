package br.com.softwareonline.store.exception;

import org.springframework.http.HttpStatus;

/** Not enough AVAILABLE license keys for the quantity in the cart (SPEC §8.4). */
public class OutOfStockException extends StoreException {
    public OutOfStockException(String productName) {
        super(HttpStatus.CONFLICT, "OUT_OF_STOCK", "Produto indisponível",
                "O produto \"" + productName + "\" está sem estoque na quantidade escolhida", null);
    }
}
