package com.flownex.fulfillment.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class FulfillmentDtos {

    private FulfillmentDtos() {
    }

    public record CompletePickTaskRequest(
            @NotNull @Positive Long pickedQty
    ) {
    }

    public record ShipOrderRequest(
            @NotBlank @Size(max = 100)
            String carrier,
            @NotBlank @Size(max = 100)
            String trackingNo
    ) {
    }
}
