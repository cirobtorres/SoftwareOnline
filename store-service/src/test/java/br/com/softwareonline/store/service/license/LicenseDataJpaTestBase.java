package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.auth.AuthTestSupport;
import br.com.softwareonline.store.domain.Cart;
import br.com.softwareonline.store.domain.LicenseKey;
import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.domain.PurchaseOrder;
import br.com.softwareonline.store.repository.CartRepository;
import br.com.softwareonline.store.repository.LicenseKeyRepository;
import br.com.softwareonline.store.repository.ProductRepository;
import br.com.softwareonline.store.repository.PurchaseOrderRepository;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * H2 in PostgreSQL mode (no Docker), schema from the entities, Flyway off. The unique
 * constraints of the license keys are declared on the entity, so H2 enforces them too.
 */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:store-licenses;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;LOCK_TIMEOUT=10000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "DOMAIN=http://localhost:3000"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
abstract class LicenseDataJpaTestBase {

    @Autowired ProductRepository products;
    @Autowired CartRepository carts;
    @Autowired PurchaseOrderRepository orders;
    @Autowired LicenseKeyRepository keys;
    @Autowired EntityManager em;

    final LicenseKeyCipher cipher = LicenseTestSupport.cipher();
    final LicenseKeyFingerprinter fingerprinter = LicenseTestSupport.fingerprinter();
    final AuthTestSupport.MutableClock clock = new AuthTestSupport.MutableClock(Instant.parse("2026-11-27T12:00:00Z"));

    Product product(String slug) {
        return products.saveAndFlush(Product.create(slug, "Produto " + slug, null, new BigDecimal("10.00"), null));
    }

    /** Keys of this product only: the assertions never depend on rows of other tests. */
    java.util.List<LicenseKey> keysOf(Product product) {
        return keys.findAll().stream().filter(key -> key.getProductId().equals(product.getId())).toList();
    }

    long count(Product product, br.com.softwareonline.store.domain.LicenseKeyStatus status) {
        return keysOf(product).stream().filter(key -> key.getStatus() == status).count();
    }

    /** One AVAILABLE key, created a little later than the previous one (allocation takes the oldest). */
    LicenseKey stock(Product product, String plaintext) {
        UUID id = UUID.randomUUID();
        LicenseKeyCipher.Encrypted encrypted = cipher.encrypt(id, plaintext);
        clock.advance(java.time.Duration.ofSeconds(1));
        return keys.saveAndFlush(LicenseKey.available(id, product.getId(), encrypted.ciphertext(), encrypted.nonce(),
                fingerprinter.fingerprint(plaintext), plaintext.substring(plaintext.length() - 4), null, clock.instant()));
    }

    /** PENDING_PAYMENT order with {@code quantity} units of the product. */
    PurchaseOrder order(Product product, int quantity) {
        Cart cart = Cart.create();
        cart.addItem(product, quantity);
        carts.saveAndFlush(cart);
        return orders.saveAndFlush(PurchaseOrder.fromCart(cart, "cliente@exemplo.com"));
    }

    String decrypt(LicenseKey key) {
        return cipher.decrypt(key.getId(), key.getKeyCiphertext(), key.getKeyNonce());
    }
}
