package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.OrderStatus;
import br.com.softwareonline.store.domain.PurchaseOrder;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Filtros da listagem de vendas do painel. */
public final class OrderSpecifications {

    private OrderSpecifications() {}

    /**
     * @param status  null = todos
     * @param from    created_at >= from (null = sem limite)
     * @param toExclusive created_at < toExclusive (null = sem limite)
     */
    public static Specification<PurchaseOrder> adminFilter(OrderStatus status, Instant from, Instant toExclusive) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (toExclusive != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), toExclusive));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
