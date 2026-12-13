package com.flownex.order.domain;

public class OrderStatePolicy {

    public boolean canCancel(OrderStatus status) {
        return status == OrderStatus.PENDING_ALLOCATION || status == OrderStatus.ALLOCATED;
    }

    public boolean canStartPicking(OrderStatus status) {
        return status == OrderStatus.ALLOCATED;
    }

    public OrderStatus afterPickingStarted(OrderStatus status) {
        if (!canStartPicking(status)) {
            throw new IllegalStateException("order must be allocated before picking");
        }
        return OrderStatus.PICKING;
    }
}
