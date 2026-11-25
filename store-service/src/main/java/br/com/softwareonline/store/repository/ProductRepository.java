package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Atenção: findById / findAll herdados ENXERGAM produtos excluídos (soft delete). Para catálogo,
 * carrinho e painel use os métodos "...DeletedAtIsNull" ou ProductSpecifications.
 */
public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    // Catálogo público
    List<Product> findByActiveTrueAndDeletedAtIsNullOrderByNameAsc();

    Optional<Product> findBySlugAndActiveTrueAndDeletedAtIsNull(String slug);

    // Carrinho e painel
    Optional<Product> findByIdAndDeletedAtIsNull(UUID id);

    boolean existsBySlugAndDeletedAtIsNull(String slug);

    boolean existsBySlugAndDeletedAtIsNullAndIdNot(String slug, UUID id);
}
