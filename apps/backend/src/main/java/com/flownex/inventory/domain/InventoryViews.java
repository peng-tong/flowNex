package com.flownex.inventory.domain;

public final class InventoryViews {

    private InventoryViews() {
    }

    public record StockView(
            String id,
            String skuId,
            String skuCode,
            String skuName,
            String warehouseId,
            String warehouseName,
            String locationId,
            String locationCode,
            long onHandQty,
            long allocatedQty,
            long availableQty
    ) {
    }

    public record LedgerView(
            String id,
            String ledgerType,
            String skuCode,
            String skuName,
            String warehouseName,
            String locationCode,
            long quantityDelta,
            long beforeOnHandQty,
            long afterOnHandQty,
            String sourceDocType,
            String sourceDocNo,
            String operatorName,
            String createdAt
    ) {
    }

    public record AdjustmentView(
            String id,
            String adjustmentNo,
            String reason,
            String status,
            long lineCount,
            String createdAt
    ) {
    }
}
