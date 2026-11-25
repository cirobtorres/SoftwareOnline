package br.com.softwareonline.store.service;

import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.dto.admin.AdminProductResponse;
import br.com.softwareonline.store.dto.admin.PageResponse;
import br.com.softwareonline.store.dto.admin.ProductRequest;
import br.com.softwareonline.store.exception.ProductNotFoundException;
import br.com.softwareonline.store.exception.ProductSlugTakenException;
import br.com.softwareonline.store.repository.ProductRepository;
import br.com.softwareonline.store.repository.ProductSpecifications;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Produtos no painel. Excluídos (soft delete) não aparecem em nenhuma operação. */
@Service
public class AdminProductService {
    public static final int MAX_PAGE_SIZE = 100;

    private final ProductRepository products;

    public AdminProductService(ProductRepository products) {
        this.products = products;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminProductResponse> list(String search, Boolean active, int page, int size) {
        PageRequest pageable = PageRequest.of(
                Math.max(page, 0),
                clampSize(size),
                Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id")));
        return PageResponse.from(
                products.findAll(ProductSpecifications.adminSearch(search, active), pageable),
                AdminProductResponse::from);
    }

    @Transactional(readOnly = true)
    public AdminProductResponse get(UUID id) {
        return AdminProductResponse.from(find(id));
    }

    @Transactional
    public AdminProductResponse create(ProductRequest request) {
        ProductRequest data = request.normalized();
        if (products.existsBySlugAndDeletedAtIsNull(data.slug())) {
            throw new ProductSlugTakenException(data.slug());
        }
        Product product = Product.create(data.slug(), data.name(), data.description(), data.price(), data.imageUrl());
        return AdminProductResponse.from(saveFlush(product, data.slug()));
    }

    @Transactional
    public AdminProductResponse update(UUID id, ProductRequest request) {
        ProductRequest data = request.normalized();
        Product product = find(id);
        if (products.existsBySlugAndDeletedAtIsNullAndIdNot(data.slug(), id)) {
            throw new ProductSlugTakenException(data.slug());
        }
        product.update(data.slug(), data.name(), data.description(), data.price(), data.imageUrl());
        return AdminProductResponse.from(saveFlush(product, data.slug()));
    }

    /**
     * Soft delete: some do catálogo, da busca e do painel; pedidos e chaves antigos continuam
     * apontando para ele; carrinhos que o contêm passam a mostrá-lo como indisponível.
     */
    @Transactional
    public void delete(UUID id) {
        find(id).softDelete();
    }

    private Product find(UUID id) {
        return products.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ProductNotFoundException(id.toString()));
    }

    // flush dentro do try: duas criações simultâneas com o mesmo slug passam pelo exists, e o
    // índice único parcial do banco é quem decide. Vira 409 em vez de 500
    private Product saveFlush(Product product, String slug) {
        try {
            return products.saveAndFlush(product);
        } catch (DataIntegrityViolationException e) {
            throw new ProductSlugTakenException(slug);
        }
    }

    static int clampSize(int size) {
        return Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    }
}
