package com.flownex.order.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderStatePolicyTest {

    private final OrderStatePolicy policy = new OrderStatePolicy();

    @Test
    void canCancelOnlyBeforePicking() {
        assertThat(policy.canCancel(OrderStatus.PENDING_ALLOCATION)).isTrue();
        assertThat(policy.canCancel(OrderStatus.ALLOCATED)).isTrue();
        assertThat(policy.canCancel(OrderStatus.PICKING)).isFalse();
        assertThat(policy.canCancel(OrderStatus.PICKED)).isFalse();
    }

    @Test
    void startsPickingOnlyFromAllocated() {
        assertThat(policy.afterPickingStarted(OrderStatus.ALLOCATED))
                .isEqualTo(OrderStatus.PICKING);
        assertThatThrownBy(() -> policy.afterPickingStarted(OrderStatus.PENDING_ALLOCATION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("order must be allocated before picking");
    }
}
