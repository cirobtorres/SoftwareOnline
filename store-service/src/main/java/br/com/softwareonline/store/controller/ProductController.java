package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.dto.ProductResponse;
import br.com.softwareonline.store.exception.ProductNotFoundException;
import br.com.softwareonline.store.repository.ProductRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductRepository repository;

    public ProductController(ProductRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<ProductResponse> list() {
        return repository.findByActiveTrueAndDeletedAtIsNullOrderByNameAsc().stream()
                .map(ProductResponse::from)
                .toList();
    }

    @GetMapping("/{slug}")
    public ProductResponse findBySlug(@PathVariable String slug) {
        return repository.findBySlugAndActiveTrueAndDeletedAtIsNull(slug)
                .map(ProductResponse::from)
                .orElseThrow(() -> new ProductNotFoundException(slug));
    }
}
