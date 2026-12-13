package com.flownex.fulfillment.domain;

public final class FulfillmentViews {

    private FulfillmentViews() {
    }

    public record PickTaskView(
            String id,
            String taskNo,
            String orderId,
            String orderNo,
            String orderLineId,
            String skuCode,
            String skuName,
            String warehouseName,
            String locationCode,
            long expectedQty,
            long pickedQty,
            String status,
            String createdAt
    ) {
    }

    public record ShipmentView(
            String id,
            String shipmentNo,
            String orderId,
            String orderNo,
            String carrier,
            String trackingNo,
            String shippedBy,
            String shippedAt
    ) {
    }
}
