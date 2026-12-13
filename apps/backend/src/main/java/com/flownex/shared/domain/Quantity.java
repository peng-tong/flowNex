package com.flownex.shared.domain;

public record Quantity(long value) {

    public Quantity {
        if (value <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
    }

    public static Quantity of(long value) {
        return new Quantity(value);
    }
}
