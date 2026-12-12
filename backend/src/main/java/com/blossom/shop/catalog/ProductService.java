package com.blossom.shop.catalog;

import com.blossom.shop.catalog.dto.ProductRequest;
import com.blossom.shop.catalog.dto.ProductResponse;
import com.blossom.shop.shared.dto.PageResponse;
import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

@Service
public class ProductService {

    private static final Set<String> ALLOWED_SORTS = Set.of("name", "price", "createdAt");
    private static final int MAX_PAGE_SIZE = 100;

    private final ProductRepository repository;
    private final ProductMapper mapper;

    public ProductService(ProductRepository repository, ProductMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> list(ProductQuery query, boolean includeInactive) {
        validatePaging(query);
        Specification<Product> specification = (root, criteriaQuery, builder) -> builder.conjunction();
        if (!includeInactive) {
            specification = specification.and(ProductSpecifications.active());
        }
        if (hasText(query.name())) {
            specification = specification.and(ProductSpecifications.nameContains(query.name().trim()));
        }
        if (hasText(query.category())) {
            specification = specification.and(ProductSpecifications.categoryEquals(query.category().trim()));
        }
        if (query.minPrice() != null) {
            specification = specification.and(ProductSpecifications.minPrice(query.minPrice()));
        }
        if (query.maxPrice() != null) {
            specification = specification.and(ProductSpecifications.maxPrice(query.maxPrice()));
        }

        Pageable pageable = PageRequest.of(
                query.page(),
                query.size(),
                parseSort(query.sort()));
        return mapper.toPage(repository.findAll(specification, pageable));
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id, boolean includeInactive) {
        Product product = find(id);
        if (!product.isActive() && !includeInactive) {
            throw new ApiException(ErrorCode.PRODUCT_NOT_FOUND, "Product not found");
        }
        return mapper.toResponse(product);
    }

    @Transactional(readOnly = true)
    public List<String> categories() {
        return repository.findActiveCategories();
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = newProduct(request.type());
        apply(product, request);
        return mapper.toResponse(repository.saveAndFlush(product));
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = find(id);
        if (product.getType() != request.type()) {
            throw new ApiException(
                    ErrorCode.PRODUCT_TYPE_IMMUTABLE, "Product type cannot be changed");
        }
        apply(product, request);
        return mapper.toResponse(repository.saveAndFlush(product));
    }

    @Transactional
    public void delete(Long id) {
        Product product = find(id);
        product.setActive(false);
        repository.save(product);
    }

    private void apply(Product product, ProductRequest request) {
        validateSubtype(request);
        product.setName(request.name().trim());
        product.setDescription(request.description().trim());
        product.setPrice(request.price());
        product.setStock(request.stock());
        product.setCategory(request.category().trim());
        product.setImageUrl(trimToNull(request.imageUrl()));
        if (request.active() != null) {
            product.setActive(request.active());
        } else if (product.getId() == null) {
            product.setActive(true);
        }

        if (product instanceof PhysicalProduct physical) {
            physical.setWeightKg(request.weightKg());
        } else if (product instanceof DigitalProduct digital) {
            digital.setDownloadUrl(trimToNull(request.downloadUrl()));
        }
    }

    private void validateSubtype(ProductRequest request) {
        if (request.type() == ProductType.PHYSICAL) {
            if (request.weightKg() == null || request.weightKg().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR,
                        "weightKg must be greater than 0 for physical products");
            }
            if (hasText(request.downloadUrl())) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR,
                        "downloadUrl is not allowed for physical products");
            }
        } else {
            if (!hasText(request.downloadUrl())
                    || !request.downloadUrl().trim().startsWith("https://")) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR,
                        "downloadUrl must be an https URL for digital products");
            }
            if (request.weightKg() != null) {
                throw new ApiException(
                        ErrorCode.VALIDATION_ERROR,
                        "weightKg is not allowed for digital products");
            }
        }
    }

    private Product find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.PRODUCT_NOT_FOUND, "Product not found"));
    }

    private Product newProduct(ProductType type) {
        return switch (type) {
            case PHYSICAL -> new PhysicalProduct();
            case DIGITAL -> new DigitalProduct();
        };
    }

    private void validatePaging(ProductQuery query) {
        if (query.page() < 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "page must be greater than or equal to 0");
        }
        if (query.size() < 1 || query.size() > MAX_PAGE_SIZE) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (query.minPrice() != null && query.maxPrice() != null
                && query.minPrice().compareTo(query.maxPrice()) > 0) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR, "minPrice must be less than or equal to maxPrice");
        }
    }

    private Sort parseSort(String sort) {
        String value = hasText(sort) ? sort.trim() : "name";
        boolean descending = value.startsWith("-");
        String property = descending ? value.substring(1) : value;
        if (!ALLOWED_SORTS.contains(property)) {
            throw new ApiException(
                    ErrorCode.SORT_NOT_ALLOWED,
                    "Allowed sort fields: name, price, createdAt");
        }
        return Sort.by(descending ? Sort.Direction.DESC : Sort.Direction.ASC, property);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String trimToNull(String value) {
        return hasText(value) ? value.trim() : null;
    }
}
