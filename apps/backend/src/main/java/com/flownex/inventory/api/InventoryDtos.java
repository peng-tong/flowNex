package com.flownex.inventory.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class InventoryDtos {

    private InventoryDtos() {
    }

    public record AdjustmentLineRequest(
            @NotBlank String skuId,
            @NotBlank String warehouseId,
            @NotBlank String locationId,
            @NotNull Long adjustmentQty
    ) {
    }

    public record CreateAdjustmentRequest(
            @NotBlank @Size(max = 500)
            String reason,
            @NotEmpty @Size(max = 200)
            List<@Valid AdjustmentLineRequest> lines
    ) {
    }
}
