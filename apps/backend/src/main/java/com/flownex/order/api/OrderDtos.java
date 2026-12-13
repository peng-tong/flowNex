package com.flownex.order.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record CreateOrderLine(
            @NotBlank String skuId,
            @NotNull @Positive Long orderedQty,
            @NotNull @DecimalMin("0.00") BigDecimal unitPrice
    ) {
    }

    public record CreateOrderRequest(
            @NotBlank @Size(max = 40)
            String channelCode,
            @NotBlank @Size(max = 100)
            String externalOrderNo,
            @NotBlank @Size(max = 100)
            String recipientName,
            @NotBlank @Size(max = 50)
            String recipientPhone,
            @NotBlank @Size(max = 500)
            String shippingAddress,
            @Size(max = 500)
            String remark,
            @NotEmpty @Size(max = 200)
            List<@Valid CreateOrderLine> lines
    ) {
    }

    public record SimulateOrderRequest(
            @NotBlank @Size(max = 100)
            String recipientName,
            @NotBlank @Size(max = 50)
            String recipientPhone,
            @NotBlank @Size(max = 500)
            String shippingAddress,
            @Size(max = 500)
            String remark,
            @NotEmpty @Size(max = 200)
            List<@Valid CreateOrderLine> lines
    ) {
    }
}
