package com.blossom.shop.shared.error;

import java.util.List;

public class InsufficientStockException extends ApiException {

    private final List<StockConflict> conflicts;

    public InsufficientStockException(List<StockConflict> conflicts) {
        super(ErrorCode.INSUFFICIENT_STOCK, "Insufficient stock for one or more products");
        this.conflicts = List.copyOf(conflicts);
    }

    public List<StockConflict> getConflicts() {
        return conflicts;
    }
}
