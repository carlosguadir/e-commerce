package com.blossom.shop.catalog;

import com.blossom.shop.catalog.dto.ProductRequest;
import com.blossom.shop.catalog.dto.ProductResponse;
import com.blossom.shop.shared.dto.PageResponse;
import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository repository;

    private ProductService service;

    @BeforeEach
    void setUp() {
        service = new ProductService(repository, new ProductMapper("USD"));
    }

    @Test
    void createsPhysicalProduct() {
        when(repository.saveAndFlush(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = service.create(new ProductRequest(
                "Trail Shoes",
                "Lightweight trail shoes.",
                new BigDecimal("119.99"),
                "sports",
                8,
                ProductType.PHYSICAL,
                new BigDecimal("0.70"),
                null,
                null,
                null));

        assertThat(response.type()).isEqualTo(ProductType.PHYSICAL);
        assertThat(response.weightKg()).isEqualByComparingTo("0.70");
        assertThat(response.downloadUrl()).isNull();
        assertThat(response.active()).isTrue();
        assertThat(response.currency()).isEqualTo("USD");
    }

    @Test
    void createsDigitalProduct() {
        when(repository.saveAndFlush(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = service.create(new ProductRequest(
                "Spring Book",
                "A digital book.",
                new BigDecimal("31.99"),
                "books",
                999,
                ProductType.DIGITAL,
                null,
                "https://example.com/book.pdf",
                null,
                null));

        assertThat(response.type()).isEqualTo(ProductType.DIGITAL);
        assertThat(response.downloadUrl()).isEqualTo("https://example.com/book.pdf");
        assertThat(response.weightKg()).isNull();
    }

    @Test
    void rejectsPhysicalProductWithoutWeight() {
        assertThatThrownBy(() -> service.create(new ProductRequest(
                "Trail Shoes",
                "Lightweight trail shoes.",
                new BigDecimal("119.99"),
                "sports",
                8,
                ProductType.PHYSICAL,
                null,
                null,
                null,
                null)))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));

        verify(repository, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void rejectsDigitalProductWithHttpUrl() {
        assertThatThrownBy(() -> service.create(new ProductRequest(
                "Bad Book",
                "Not secure.",
                new BigDecimal("9.99"),
                "books",
                1,
                ProductType.DIGITAL,
                null,
                "http://example.com/book.pdf",
                null,
                null)))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void updateRejectsTypeChange() {
        PhysicalProduct existing = physicalProduct();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.update(1L, new ProductRequest(
                existing.getName(),
                existing.getDescription(),
                existing.getPrice(),
                existing.getCategory(),
                existing.getStock(),
                ProductType.DIGITAL,
                null,
                "https://example.com/book.pdf",
                null,
                null)))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.PRODUCT_TYPE_IMMUTABLE));
    }

    @Test
    void deleteIsLogical() {
        PhysicalProduct existing = physicalProduct();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        service.delete(1L);

        assertThat(existing.isActive()).isFalse();
        verify(repository).save(existing);
    }

    @Test
    void getHidesInactiveProductFromPublicCaller() {
        PhysicalProduct existing = physicalProduct();
        existing.setActive(false);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.get(1L, false))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.PRODUCT_NOT_FOUND));
    }

    @Test
    void getShowsInactiveProductToAdmin() {
        PhysicalProduct existing = physicalProduct();
        existing.setActive(false);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        ProductResponse response = service.get(1L, true);

        assertThat(response.active()).isFalse();
    }

    @Test
    void listRejectsSortOutsideWhitelist() {
        assertThatThrownBy(() -> service.list(
                new ProductQuery(null, null, null, null, 0, 20, "stock"), false))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.SORT_NOT_ALLOWED));
    }

    @Test
    void listRejectsInvertedPriceRange() {
        assertThatThrownBy(() -> service.list(
                new ProductQuery(null, null, new BigDecimal("100"), new BigDecimal("10"), 0, 20, "name"), false))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void listRejectsOversizedPage() {
        assertThatThrownBy(() -> service.list(
                new ProductQuery(null, null, null, null, 0, 101, "name"), false))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void listMapsPageAndUsesDescendingSort() {
        PhysicalProduct product = physicalProduct();
        when(repository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(product)));

        PageResponse<ProductResponse> response = service.list(
                new ProductQuery("shoe", "sports", null, null, 0, 10, "-price"), false);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).name()).isEqualTo("Trail Shoes");
        assertThat(response.totalElements()).isEqualTo(1);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), captor.capture());
        assertThat(captor.getValue().getSort().getOrderFor("price"))
                .isNotNull()
                .extracting(Sort.Order::getDirection)
                .isEqualTo(Sort.Direction.DESC);
    }

    private PhysicalProduct physicalProduct() {
        PhysicalProduct product = new PhysicalProduct();
        product.setName("Trail Shoes");
        product.setDescription("Lightweight trail shoes.");
        product.setPrice(new BigDecimal("119.99"));
        product.setCategory("sports");
        product.setStock(8);
        product.setWeightKg(new BigDecimal("0.70"));
        product.setActive(true);
        return product;
    }
}
