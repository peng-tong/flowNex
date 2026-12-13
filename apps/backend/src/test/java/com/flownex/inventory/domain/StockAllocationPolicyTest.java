package com.flownex.inventory.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockAllocationPolicyTest {

    private final StockAllocationPolicy policy = new StockAllocationPolicy();

    @Test
    void allocatesAcrossLocationsInIdOrder() {
        List<StockCandidate> candidates = List.of(
                new StockCandidate(20L, 3),
                new StockCandidate(10L, 2)
        );

        List<StockAllocation> result = policy.allocate(candidates, 4);

        assertThat(result).containsExactly(
                new StockAllocation(10L, 2),
                new StockAllocation(20L, 2)
        );
    }

    @Test
    void rejectsDemandWhenTotalStockIsInsufficient() {
        List<StockCandidate> candidates = List.of(new StockCandidate(10L, 2));

        assertThatThrownBy(() -> policy.allocate(candidates, 3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("insufficient available stock");
    }

    @Test
    void rejectsNonPositiveDemand() {
        List<StockCandidate> candidates = List.of(new StockCandidate(10L, 2));

        assertThatThrownBy(() -> policy.allocate(candidates, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("quantity must be positive");
    }
}
