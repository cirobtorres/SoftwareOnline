package br.com.softwareonline.store.dto.admin;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ProductRequestValidationTest {

    static ValidatorFactory factory;
    static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static Set<String> invalidFields(ProductRequest request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void acceptsAValidProduct() {
        assertThat(invalidFields(new ProductRequest("autocad-2026", "AutoCAD", null, new BigDecimal("299.90"), "https://cdn.exemplo.com/a.png")))
                .isEmpty();
    }

    @Test
    void rejectsBadSlugMissingNameAndZeroPrice() {
        assertThat(invalidFields(new ProductRequest("AutoCAD 2026", " ", null, BigDecimal.ZERO, null)))
                .containsExactlyInAnyOrder("slug", "name", "price");
    }

    @Test
    void rejectsTooManyDecimalsAndNonHttpImage() {
        assertThat(invalidFields(new ProductRequest("autocad", "AutoCAD", null, new BigDecimal("10.999"), "ftp://x")))
                .containsExactlyInAnyOrder("price", "imageUrl");
    }

    @Test
    void messagesArePortuguese() {
        Set<String> messages = validator.validate(new ProductRequest("", "AutoCAD", null, null, null)).stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
        assertThat(messages).contains("Informe o slug.", "Informe o preço.");
    }
}
