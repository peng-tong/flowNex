package com.flownex.inventory.domain;

import com.flownex.shared.domain.Quantity;

public record StockPosition(long onHand, long allocated) {

    public StockPosition {
        if (onHand < 0 || allocated < 0) {
            throw new IllegalArgumentException("stock quantities cannot be negative");
        }
        if (allocated > onHand) {
            throw new IllegalArgumentException("allocated quantity cannot exceed on-hand quantity");
        }
    }

    public static StockPosition of(long onHand, long allocated) {
        return new StockPosition(onHand, allocated);
    }

    public long available() {
        return onHand - allocated;
    }

    public StockPosition reserve(long quantity) {
        Quantity.of(quantity);
        if (quantity > available()) {
            throw new IllegalArgumentException("insufficient available stock");
        }
        return new StockPosition(onHand, allocated + quantity);
    }
}
