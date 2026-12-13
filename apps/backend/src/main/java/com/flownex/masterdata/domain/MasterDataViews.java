package com.flownex.masterdata.domain;

import java.util.List;

public final class MasterDataViews {

    private MasterDataViews() {
    }

    public record OrganizationView(
            String id,
            String code,
            String name,
            String status
    ) {
    }

    public record WarehouseView(
            String id,
            String orgId,
            String code,
            String name,
            String status
    ) {
    }

    public record LocationView(
            String id,
            String warehouseId,
            String warehouseName,
            String code,
            String name,
            String status
    ) {
    }

    public record ProductView(
            String id,
            String code,
            String name,
            String status
    ) {
    }

    public record SkuView(
            String id,
            String productId,
            String productName,
            String code,
            String name,
            String specification,
            String barcode,
            String unit,
            String status
    ) {
    }

    public record SupplierView(
            String id,
            String code,
            String name,
            String contactName,
            String phone,
            String status
    ) {
    }

    public record OptionView(
            String id,
            String code,
            String name,
            String detail,
            String warehouseId
    ) {
    }

    public record MasterDataOptions(
            List<OptionView> warehouses,
            List<OptionView> locations,
            List<OptionView> skus,
            List<OptionView> suppliers
    ) {
    }
}
