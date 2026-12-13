package com.flownex.inventory.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockPositionTest {

    @Test
    void calculatesAvailableQuantity() {
        StockPosition position = StockPosition.of(10, 4);

        assertThat(position.available()).isEqualTo(6);
    }

    @Test
    void reserveReturnsNewPosition() {
        StockPosition position = StockPosition.of(10, 4);

        StockPosition reserved = position.reserve(6);

        assertThat(reserved.onHand()).isEqualTo(10);
        assertThat(reserved.allocated()).isEqualTo(10);
        assertThat(reserved.available()).isZero();
        assertThat(position.allocated()).isEqualTo(4);
    }

    @Test
    void reserveFailsWithoutChangingStock() {
        StockPosition position = StockPosition.of(10, 4);

        assertThatThrownBy(() -> position.reserve(7))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("insufficient available stock");
        assertThat(position).isEqualTo(StockPosition.of(10, 4));
    }

    @Test
    void rejectsAllocatedQuantityAboveOnHandQuantity() {
        assertThatThrownBy(() -> StockPosition.of(2, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("allocated quantity cannot exceed on-hand quantity");
    }
}
