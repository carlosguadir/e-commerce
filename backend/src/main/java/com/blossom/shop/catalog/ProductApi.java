package com.blossom.shop.catalog;

import com.blossom.shop.shared.error.ApiException;
import com.blossom.shop.shared.error.ErrorCode;
import com.blossom.shop.shared.error.InsufficientStockException;
import com.blossom.shop.shared.error.StockConflict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ProductApi {

    private final ProductRepository repository;

    public ProductApi(ProductRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ProductSnapshot> findForOrder(Collection<Long> productIds) {
        return repository.findAllById(productIds).stream()
                .map(ProductSnapshot::from)
                .toList();
    }

    @Transactional
    public void reserveStock(Map<Long, Integer> quantities) {
        Map<Long, Product> products = loadProducts(quantities.keySet());
        List<StockConflict> conflicts = new ArrayList<>();

        quantities.forEach((productId, quantity) -> {
            Product product = products.get(productId);
            if (!product.isActive()) {
                throw new ApiException(
                        ErrorCode.PRODUCT_INACTIVE, "Product is inactive: " + productId);
            }
            if (product.getStock() < quantity) {
                conflicts.add(new StockConflict(productId, quantity, product.getStock()));
            }
        });

        if (!conflicts.isEmpty()) {
            throw new InsufficientStockException(conflicts);
        }

        quantities.forEach((productId, quantity) -> {
            Product product = products.get(productId);
            product.setStock(product.getStock() - quantity);
            repository.save(product);
        });
    }

    @Transactional
    public void releaseStock(Map<Long, Integer> quantities) {
        Map<Long, Product> products = loadProducts(quantities.keySet());
        quantities.forEach((productId, quantity) -> {
            Product product = products.get(productId);
            product.setStock(product.getStock() + quantity);
            repository.save(product);
        });
    }

    private Map<Long, Product> loadProducts(Collection<Long> productIds) {
        Map<Long, Product> products = new HashMap<>();
        repository.findAllById(productIds)
                .forEach(product -> products.put(product.getId(), product));
        if (products.size() != productIds.size()) {
            throw new ApiException(
                    ErrorCode.PRODUCT_NOT_FOUND, "One or more products do not exist");
        }
        return products;
    }
}
