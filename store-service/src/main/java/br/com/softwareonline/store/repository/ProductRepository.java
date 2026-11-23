package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    List<Product> findByActiveTrueOrderByNameAsc();

    Optional<Product> findBySlugAndActiveTrue(String slug);
}
