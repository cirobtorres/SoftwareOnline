package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.Product;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Filtros da listagem de produtos do painel. Nunca inclui excluídos. */
public final class ProductSpecifications {

    private ProductSpecifications() {}

    /**
     * @param search parte do nome ou do slug, sem diferenciar maiúsculas (null/vazio = todos)
     * @param active true/false filtra pela situação no catálogo (null = todos)
     */
    public static Specification<Product> adminSearch(String search, Boolean active) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isNull(root.get("deletedAt")));

            if (search != null && !search.isBlank()) {
                String pattern = "%" + escapeLike(search.trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern, '\\'),
                        cb.like(cb.lower(root.get("slug")), pattern, '\\')));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** "%" e "_" digitados na busca são literais, não curingas. */
    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
