package com.flownex.order.domain;

public enum OrderStatus {
    PENDING_ALLOCATION,
    ALLOCATED,
    PICKING,
    PICKED,
    SHIPPED,
    CANCELLED
}
