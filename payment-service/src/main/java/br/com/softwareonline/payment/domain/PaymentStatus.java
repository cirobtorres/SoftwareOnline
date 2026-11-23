package br.com.softwareonline.payment.domain;

import java.util.Optional;

public enum PaymentStatus {
    REJECTED(1),
    CANCELLED(1),
    PENDING(2),
    IN_PROCESS(3),
    APPROVED(4),
    REFUNDED(5),
    CHARGED_BACK(5);

    // Usado para decidir qual tentativa de pagamento "vence" quando o cliente tenta pagar mais de uma vez
    private final int priority;

    PaymentStatus(int priority) {
        this.priority = priority;
    }

    public int priority() {
        return priority;
    }

    /** Converte o status do Mercado Pago; vazio se for um status desconhecido. */
    public static Optional<PaymentStatus> fromMercadoPago(String status) {
        if (status == null) {
            return Optional.empty();
        }
        return switch (status) {
            case "pending" -> Optional.of(PENDING);
            case "in_process", "authorized", "in_mediation" -> Optional.of(IN_PROCESS);
            case "approved" -> Optional.of(APPROVED);
            case "rejected" -> Optional.of(REJECTED);
            case "cancelled" -> Optional.of(CANCELLED);
            case "refunded" -> Optional.of(REFUNDED);
            case "charged_back" -> Optional.of(CHARGED_BACK);
            default -> Optional.empty();
        };
    }
}
