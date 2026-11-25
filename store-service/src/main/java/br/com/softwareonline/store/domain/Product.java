package br.com.softwareonline.store.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Produto do catálogo.
 *
 * Exclusão é SOFT DELETE (deletedAt): pedidos antigos, carrinhos e chaves continuam apontando
 * para a linha. Não há @SQLRestriction de propósito: ela também filtraria o join carrinho ->
 * produto, e o carrinho precisa enxergar o produto excluído para mostrá-lo como indisponível.
 * O filtro é explícito nos repositórios (métodos "...DeletedAtIsNull" e ProductSpecifications).
 */
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Identificador amigável para URL (ex.: "autocad"). Único entre os produtos não excluídos
    // (índice único parcial uq_products_slug_not_deleted)
    @Column(nullable = false, length = 100)
    private String slug;

    @Column(nullable = false, length = 256)
    private String name;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    // Fora do catálogo sem ser excluído (despublicar fica para outra fase)
    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected Product() {}

    public static Product create(
            String slug,
            String name,
            String description,
            BigDecimal price,
            String imageUrl
    ) {
        Product product = new Product();
        product.update(slug, name, description, price, imageUrl);
        product.active = true;
        return product;
    }

    /** Edição pelo painel. O preço novo vale para carrinhos; pedidos guardam o preço da compra. */
    public void update(String slug, String name, String description, BigDecimal price, String imageUrl) {
        this.slug = slug;
        this.name = name;
        this.description = description;
        this.price = price;
        this.imageUrl = imageUrl;
    }

    public void softDelete() {
        if (deletedAt == null) {
            this.deletedAt = Instant.now();
        }
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    /** Pode ser comprado: ativo e não excluído. */
    public boolean isAvailable() {
        return active && deletedAt == null;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public String getImageUrl() { return imageUrl; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getDeletedAt() { return deletedAt; }
}
