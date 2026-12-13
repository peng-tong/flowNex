package com.flownex.order.domain;

import java.math.BigDecimal;
import java.util.List;

public final class OrderViews {

    private OrderViews() {
    }

    public record OrderSummary(
            String id,
            String orderNo,
            String channelCode,
            String externalOrderNo,
            String status,
            String sourceType,
            String recipientName,
            long lineCount,
            long totalQty,
            BigDecimal totalAmount,
            String createdAt
    ) {
    }

    public record OrderLineView(
            String id,
            String skuId,
            String skuCode,
            String skuName,
            long orderedQty,
            long allocatedQty,
            long shippedQty,
            BigDecimal unitPrice
    ) {
    }

    public record AllocationView(
            String id,
            String orderLineId,
            String stockId,
            String skuCode,
            String skuName,
            String warehouseName,
            String locationCode,
            long allocatedQty,
            long pickedQty,
            String status
    ) {
    }

    public record OrderHeader(
            String id,
            String orderNo,
            String channelCode,
            String externalOrderNo,
            String status,
            String sourceType,
            String recipientName,
            String recipientPhone,
            String shippingAddress,
            String remark,
            BigDecimal totalAmount,
            String createdAt
    ) {
    }

    public record OrderDetail(
            String id,
            String orderNo,
            String channelCode,
            String externalOrderNo,
            String status,
            String sourceType,
            String recipientName,
            String recipientPhone,
            String shippingAddress,
            String remark,
            BigDecimal totalAmount,
            String createdAt,
            List<OrderLineView> lines,
            List<AllocationView> allocations
    ) {
    }
}
