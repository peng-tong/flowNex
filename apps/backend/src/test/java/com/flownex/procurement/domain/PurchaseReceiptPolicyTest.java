package com.flownex.procurement.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PurchaseReceiptPolicyTest {

    private final PurchaseReceiptPolicy policy = new PurchaseReceiptPolicy();

    @Test
    void permitsPartialReceipt() {
        long result = policy.receive(10, 4, 3);

        assertThat(result).isEqualTo(7);
    }

    @Test
    void permitsReceiptUpToRemainingQuantity() {
        long result = policy.receive(10, 9, 1);

        assertThat(result).isEqualTo(10);
    }

    @Test
    void rejectsReceiptAboveRemainingQuantity() {
        assertThatThrownBy(() -> policy.receive(10, 9, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("receipt exceeds ordered quantity");
    }

    @Test
    void rejectsNegativeValues() {
        assertThatThrownBy(() -> policy.receive(10, -1, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("quantities must be non-negative");
    }
}
