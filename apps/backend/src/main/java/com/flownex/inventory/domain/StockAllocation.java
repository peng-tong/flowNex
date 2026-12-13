package com.flownex.inventory.domain;

import com.flownex.shared.domain.Quantity;

public record StockAllocation(long locationId, long quantity) {

    public StockAllocation {
        if (locationId <= 0) {
            throw new IllegalArgumentException("location id must be positive");
        }
        Quantity.of(quantity);
    }
}
