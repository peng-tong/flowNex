package com.flownex.procurement.domain;

import java.math.BigDecimal;
import java.util.List;

public final class ProcurementViews {

    private ProcurementViews() {
    }

    public record PurchaseOrderSummary(
            String id,
            String orderNo,
            String supplierName,
            String warehouseName,
            String status,
            BigDecimal totalAmount,
            long lineCount,
            String createdAt
    ) {
    }

    public record PurchaseOrderLine(
            String id,
            String skuId,
            String skuCode,
            String skuName,
            long orderedQty,
            long receivedQty,
            BigDecimal unitPrice
    ) {
    }

    public record PurchaseReceipt(
            String id,
            String receiptNo,
            String receivedAt,
            long totalQty
    ) {
    }

    public record PurchaseOrderHeader(
            String id,
            String orderNo,
            String supplierId,
            String supplierName,
            String warehouseId,
            String warehouseName,
            String status,
            String rejectionReason,
            BigDecimal totalAmount,
            String submittedAt,
            String approvedAt,
            String createdAt
    ) {
    }

    public record PurchaseOrderDetail(
            String id,
            String orderNo,
            String supplierId,
            String supplierName,
            String warehouseId,
            String warehouseName,
            String status,
            String rejectionReason,
            BigDecimal totalAmount,
            String submittedAt,
            String approvedAt,
            String createdAt,
            List<PurchaseOrderLine> lines,
            List<PurchaseReceipt> receipts
    ) {
    }

    public record PurchaseReceiptResult(
            String receiptId,
            String receiptNo,
            String orderStatus,
            long receivedNow,
            long totalReceived,
            long totalOrdered
    ) {
    }
}
