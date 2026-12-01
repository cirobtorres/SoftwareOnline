package br.com.softwareonline.store.controller;

import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.dto.ProductResponse;
import br.com.softwareonline.store.exception.ProductNotFoundException;
import br.com.softwareonline.store.repository.ProductRepository;
import br.com.softwareonline.store.service.license.LicenseStock;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductRepository repository;
    private final LicenseStock stock;

    public ProductController(ProductRepository repository, LicenseStock stock) {
        this.repository = repository;
        this.stock = stock;
    }

    /** Products without AVAILABLE keys stay in the catalog, with available = false ("indisponível"). */
    @GetMapping
    public List<ProductResponse> list() {
        List<Product> products = repository.findByActiveTrueAndDeletedAtIsNullOrderByNameAsc();
        Map<UUID, Long> available = stock.available(products.stream().map(Product::getId).toList());
        return products.stream()
                .map(product -> ProductResponse.from(product, available.getOrDefault(product.getId(), 0L) > 0))
                .toList();
    }

    @GetMapping("/{slug}")
    public ProductResponse findBySlug(@PathVariable String slug) {
        Product product = repository.findBySlugAndActiveTrueAndDeletedAtIsNull(slug)
                .orElseThrow(() -> new ProductNotFoundException(slug));
        return ProductResponse.from(product, stock.available(product.getId()) > 0);
    }
}
