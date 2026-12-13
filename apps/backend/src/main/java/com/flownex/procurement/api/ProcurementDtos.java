package com.flownex.procurement.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public final class ProcurementDtos {

    private ProcurementDtos() {
    }

    public record CreatePurchaseOrderLine(
            @NotBlank String skuId,
            @NotNull @Positive Long orderedQty,
            @NotNull @DecimalMin("0.00") BigDecimal unitPrice
    ) {
    }

    public record CreatePurchaseOrderRequest(
            @NotBlank String supplierId,
            @NotBlank String warehouseId,
            @NotEmpty @Size(max = 200)
            List<@Valid CreatePurchaseOrderLine> lines
    ) {
    }

    public record RejectPurchaseOrderRequest(
            @NotBlank @Size(max = 500)
            String reason
    ) {
    }

    public record ReceiptLineRequest(
            @NotBlank String purchaseOrderLineId,
            @NotNull @Positive Long receivedQty,
            @NotBlank String targetLocationId
    ) {
    }

    public record ReceivePurchaseOrderRequest(
            @NotEmpty @Size(max = 200)
            List<@Valid ReceiptLineRequest> lines
    ) {
    }
}
