package com.flownex.masterdata.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class MasterDataDtos {

    private MasterDataDtos() {
    }

    public record UpsertWarehouseRequest(
            @NotBlank @Size(max = 64)
            String code,
            @NotBlank @Size(max = 100)
            String name,
            @Pattern(regexp = "ACTIVE|INACTIVE")
            String status
    ) {
    }

    public record UpsertLocationRequest(
            @NotBlank
            String warehouseId,
            @NotBlank @Size(max = 64)
            String code,
            @NotBlank @Size(max = 100)
            String name,
            @Pattern(regexp = "ACTIVE|INACTIVE")
            String status
    ) {
    }

    public record UpsertProductRequest(
            @NotBlank @Size(max = 64)
            String code,
            @NotBlank @Size(max = 200)
            String name,
            @Pattern(regexp = "ACTIVE|INACTIVE")
            String status
    ) {
    }

    public record UpsertSkuRequest(
            @NotBlank
            String productId,
            @NotBlank @Size(max = 64)
            String code,
            @NotBlank @Size(max = 200)
            String name,
            @Size(max = 255)
            String specification,
            @Size(max = 64)
            String barcode,
            @NotBlank @Size(max = 20)
            String unit,
            @Pattern(regexp = "ACTIVE|INACTIVE")
            String status
    ) {
    }

    public record UpsertSupplierRequest(
            @NotBlank @Size(max = 64)
            String code,
            @NotBlank @Size(max = 200)
            String name,
            @Size(max = 100)
            String contactName,
            @Size(max = 50)
            String phone,
            @Pattern(regexp = "ACTIVE|INACTIVE")
            String status
    ) {
    }
}
