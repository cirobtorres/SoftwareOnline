package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.Cart;
import br.com.softwareonline.store.domain.OrderStatus;
import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.domain.PurchaseOrder;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Queries of the admin area against H2 in PostgreSQL mode (no Docker).
 * Schema comes from the entities (Flyway off): the PostgreSQL-only parts of the migrations
 * (partial unique index on slug) are covered by the service tests + the Testcontainers context test.
 */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:store-admin;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "DOMAIN=http://localhost:3000"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AdminQueriesDataJpaTest {

    @Autowired ProductRepository products;
    @Autowired CartRepository carts;
    @Autowired PurchaseOrderRepository orders;
    @Autowired EntityManager em;

    private Product product(String slug, String name) {
        return products.save(Product.create(slug, name, null, new BigDecimal("10.00"), null));
    }

    private PurchaseOrder order(Product product, String createdAt, OrderStatus status) {
        Cart cart = Cart.create();
        cart.addItem(product, 1);
        carts.save(cart);
        PurchaseOrder order = orders.save(PurchaseOrder.fromCart(cart, "cliente@exemplo.com"));
        if (status == OrderStatus.PAID) order.confirmPayment(true);
        em.flush();
        em.createNativeQuery("update orders set created_at = :at where id = :id")
                .setParameter("at", Instant.parse(createdAt))
                .setParameter("id", order.getId())
                .executeUpdate();
        return order;
    }

    @Test
    void catalogAndAdminSearchIgnoreDeletedProducts() {
        product("autocad", "AutoCAD");
        product("coreldraw", "CorelDRAW");
        Product deleted = product("autocad-lt", "AutoCAD LT");
        deleted.softDelete();
        em.flush();

        assertThat(products.findByActiveTrueAndDeletedAtIsNullOrderByNameAsc())
                .extracting(Product::getSlug).containsExactly("autocad", "coreldraw");
        assertThat(products.findBySlugAndActiveTrueAndDeletedAtIsNull("autocad-lt")).isEmpty();
        assertThat(products.findByIdAndDeletedAtIsNull(deleted.getId())).isEmpty();
        assertThat(products.existsBySlugAndDeletedAtIsNull("autocad-lt")).isFalse();

        Page<Product> found = products.findAll(ProductSpecifications.adminSearch("AUTO", null), PageRequest.of(0, 10, Sort.by("name")));
        assertThat(found.getContent()).extracting(Product::getSlug).containsExactly("autocad");
        assertThat(found.getTotalElements()).isEqualTo(1);
    }

    @Test
    void deletedSlugCanBeUsedAgain() {
        Product old = product("windows-11-pro", "Windows 11 Pro");
        old.softDelete();
        em.flush();

        Product replacement = product("windows-11-pro", "Windows 11 Pro (nova)");
        em.flush();

        assertThat(products.findBySlugAndActiveTrueAndDeletedAtIsNull("windows-11-pro"))
                .get().extracting(Product::getId).isEqualTo(replacement.getId());
    }

    @Test
    void searchTreatsLikeWildcardsAsText() {
        product("cem-por-cento", "100% Antivírus");
        product("outro", "Outro produto");
        em.flush();

        assertThat(products.findAll(ProductSpecifications.adminSearch("%", null), PageRequest.of(0, 10)).getContent())
                .extracting(Product::getSlug).containsExactly("cem-por-cento");
    }

    @Test
    void ordersFilterByStatusAndPeriodNewestFirst() {
        Product product = product("autocad", "AutoCAD");
        PurchaseOrder octoberPaid = order(product, "2026-10-15T12:00:00Z", OrderStatus.PAID);
        PurchaseOrder novemberPending = order(product, "2026-11-10T12:00:00Z", OrderStatus.PENDING_PAYMENT);
        PurchaseOrder novemberPaid = order(product, "2026-11-20T12:00:00Z", OrderStatus.PAID);
        em.clear();

        PageRequest newestFirst = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<PurchaseOrder> all = orders.findAll(OrderSpecifications.adminFilter(null, null, null), newestFirst);
        assertThat(all.getContent()).extracting(PurchaseOrder::getId)
                .containsExactly(novemberPaid.getId(), novemberPending.getId(), octoberPaid.getId());

        Page<PurchaseOrder> paid = orders.findAll(OrderSpecifications.adminFilter(OrderStatus.PAID, null, null), newestFirst);
        assertThat(paid.getTotalElements()).isEqualTo(2);

        Page<PurchaseOrder> november = orders.findAll(OrderSpecifications.adminFilter(null,
                Instant.parse("2026-11-01T03:00:00Z"), Instant.parse("2026-12-01T03:00:00Z")), newestFirst);
        assertThat(november.getContent()).extracting(PurchaseOrder::getId)
                .containsExactly(novemberPaid.getId(), novemberPending.getId());

        Page<PurchaseOrder> paidInNovember = orders.findAll(OrderSpecifications.adminFilter(OrderStatus.PAID,
                Instant.parse("2026-11-01T03:00:00Z"), Instant.parse("2026-12-01T03:00:00Z")), PageRequest.of(0, 1, newestFirst.getSort()));
        assertThat(paidInNovember.getTotalElements()).isEqualTo(1);
        assertThat(paidInNovember.getContent()).extracting(PurchaseOrder::getId).containsExactly(novemberPaid.getId());
    }

    @Test
    void orderKeepsTheSnapshotAfterTheProductChangesOrIsDeleted() {
        Product product = product("autocad", "AutoCAD");
        PurchaseOrder order = order(product, "2026-11-20T12:00:00Z", OrderStatus.PAID);

        product.update("autocad", "AutoCAD (renomeado)", null, new BigDecimal("999.00"), null);
        product.softDelete();
        em.flush();
        em.clear();

        PurchaseOrder reloaded = orders.findWithItemsById(order.getId()).orElseThrow();
        assertThat(reloaded.getItems()).singleElement().satisfies(item -> {
            assertThat(item.getTitle()).isEqualTo("AutoCAD");
            assertThat(item.getUnitPrice()).isEqualByComparingTo("10.00");
        });
    }
}
