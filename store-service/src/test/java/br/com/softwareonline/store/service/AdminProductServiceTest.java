package br.com.softwareonline.store.service;

import br.com.softwareonline.store.TestFixtures;
import br.com.softwareonline.store.domain.Product;
import br.com.softwareonline.store.dto.admin.AdminProductResponse;
import br.com.softwareonline.store.dto.admin.ProductRequest;
import br.com.softwareonline.store.exception.ProductNotFoundException;
import br.com.softwareonline.store.exception.ProductSlugTakenException;
import br.com.softwareonline.store.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminProductServiceTest {

    @Mock
    ProductRepository products;

    @InjectMocks
    AdminProductService service;

    private static ProductRequest request(String slug) {
        return new ProductRequest(" " + slug + " ", "  AutoCAD  ", "   ", new BigDecimal("299.90"), "");
    }

    @Test
    void createTrimsOptionalFieldsAndSaves() {
        when(products.existsBySlugAndDeletedAtIsNull("autocad")).thenReturn(false);
        when(products.saveAndFlush(any(Product.class))).thenAnswer(call -> call.getArgument(0));

        AdminProductResponse created = service.create(request("autocad"));

        assertThat(created.slug()).isEqualTo("autocad");
        assertThat(created.name()).isEqualTo("AutoCAD");
        assertThat(created.description()).isNull();
        assertThat(created.imageUrl()).isNull();
        assertThat(created.active()).isTrue();
    }

    @Test
    void createRejectsSlugOfAnotherLiveProduct() {
        when(products.existsBySlugAndDeletedAtIsNull("autocad")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("autocad"))).isInstanceOf(ProductSlugTakenException.class);
        verify(products, never()).saveAndFlush(any());
    }

    @Test
    void createTurnsUniqueIndexRaceInto409() {
        when(products.existsBySlugAndDeletedAtIsNull("autocad")).thenReturn(false);
        when(products.saveAndFlush(any(Product.class))).thenThrow(new DataIntegrityViolationException("uq_products_slug_not_deleted"));

        assertThatThrownBy(() -> service.create(request("autocad"))).isInstanceOf(ProductSlugTakenException.class);
    }

    @Test
    void updateChangesFieldsOfLiveProduct() {
        Product product = TestFixtures.product("autocad", "10.00");
        UUID id = product.getId();
        when(products.findByIdAndDeletedAtIsNull(id)).thenReturn(Optional.of(product));
        when(products.existsBySlugAndDeletedAtIsNullAndIdNot("autocad-2026", id)).thenReturn(false);
        when(products.saveAndFlush(product)).thenReturn(product);

        AdminProductResponse updated = service.update(id,
                new ProductRequest("autocad-2026", "AutoCAD 2026", "Nova", new BigDecimal("349.00"), null));

        assertThat(updated.slug()).isEqualTo("autocad-2026");
        assertThat(updated.price()).isEqualByComparingTo("349.00");
        assertThat(product.getDescription()).isEqualTo("Nova");
    }

    @Test
    void updateRejectsSlugUsedByAnotherProduct() {
        Product product = TestFixtures.product("autocad", "10.00");
        when(products.findByIdAndDeletedAtIsNull(product.getId())).thenReturn(Optional.of(product));
        when(products.existsBySlugAndDeletedAtIsNullAndIdNot("coreldraw", product.getId())).thenReturn(true);

        assertThatThrownBy(() -> service.update(product.getId(), request("coreldraw")))
                .isInstanceOf(ProductSlugTakenException.class);
        assertThat(product.getSlug()).isEqualTo("autocad");
    }

    @Test
    void deletedOrUnknownProductIsNotFound() {
        UUID id = UUID.randomUUID();
        when(products.findByIdAndDeletedAtIsNull(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id)).isInstanceOf(ProductNotFoundException.class);
        assertThatThrownBy(() -> service.update(id, request("x"))).isInstanceOf(ProductNotFoundException.class);
        assertThatThrownBy(() -> service.delete(id)).isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void deleteIsSoftDelete() {
        Product product = TestFixtures.product("autocad", "10.00");
        when(products.findByIdAndDeletedAtIsNull(product.getId())).thenReturn(Optional.of(product));

        service.delete(product.getId());

        assertThat(product.isDeleted()).isTrue();
        assertThat(product.isAvailable()).isFalse();
        verify(products, never()).delete(ArgumentMatchers.<Product>any());
        verify(products, never()).deleteById(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void listClampsPageSizeAndSortsByName() {
        when(products.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        service.list("auto", null, -3, 5000);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(products).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(AdminProductService.MAX_PAGE_SIZE);
        assertThat(pageable.getValue().getSort().getOrderFor("name")).isNotNull();
    }
}
