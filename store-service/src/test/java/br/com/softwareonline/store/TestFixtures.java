package br.com.softwareonline.store;

import br.com.softwareonline.store.domain.Product;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.UUID;

/** Builders for unit tests (entities without a database have no id). */
public final class TestFixtures {

    private TestFixtures() {}

    public static Product product(String slug, String price) {
        Product product = Product.create(slug, "Produto " + slug, null, new BigDecimal(price), null);
        ReflectionTestUtils.setField(product, "id", UUID.randomUUID());
        return product;
    }
}
