package com.flownex.inventory.domain;

public record StockCandidate(long locationId, long availableQuantity) {

    public StockCandidate {
        if (locationId <= 0) {
            throw new IllegalArgumentException("location id must be positive");
        }
        if (availableQuantity < 0) {
            throw new IllegalArgumentException("available quantity cannot be negative");
        }
    }
}
