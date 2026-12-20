package com.flownex.masterdata.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.masterdata.api.MasterDataDtos.UpsertLocationRequest;
import com.flownex.masterdata.api.MasterDataDtos.UpsertProductRequest;
import com.flownex.masterdata.api.MasterDataDtos.UpsertSkuRequest;
import com.flownex.masterdata.api.MasterDataDtos.UpsertSupplierRequest;
import com.flownex.masterdata.api.MasterDataDtos.UpsertWarehouseRequest;
import com.flownex.masterdata.application.MasterDataService;
import com.flownex.shared.audit.Audited;
import com.flownex.masterdata.domain.MasterDataViews.LocationView;
import com.flownex.masterdata.domain.MasterDataViews.MasterDataOptions;
import com.flownex.masterdata.domain.MasterDataViews.OrganizationView;
import com.flownex.masterdata.domain.MasterDataViews.ProductView;
import com.flownex.masterdata.domain.MasterDataViews.SkuView;
import com.flownex.masterdata.domain.MasterDataViews.SupplierView;
import com.flownex.masterdata.domain.MasterDataViews.WarehouseView;
import com.flownex.shared.api.ApiResponse;
import com.flownex.shared.api.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1")
public class MasterDataController {

    private final MasterDataService service;

    public MasterDataController(MasterDataService service) {
        this.service = service;
    }

    @GetMapping("/organizations/current")
    public ApiResponse<OrganizationView> currentOrganization() {
        return new ApiResponse<>(service.currentOrganization());
    }

    @GetMapping("/master-data/options")
    public ApiResponse<MasterDataOptions> options() {
        return new ApiResponse<>(service.options());
    }

    @GetMapping("/warehouses")
    public ApiResponse<PageResponse<WarehouseView>> warehouses(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        requireMasterData();
        return new ApiResponse<>(service.warehouses(keyword, status, page, pageSize));
    }

    @PostMapping("/warehouses")
    @Audited(resource = "WAREHOUSE", action = "CREATE", resourceNo = "#result.data().code()")
    public ApiResponse<WarehouseView> createWarehouse(
            @Valid @RequestBody UpsertWarehouseRequest request
    ) {
        requireMasterData();
        return new ApiResponse<>(service.createWarehouse(request, actorId()));
    }

    @PutMapping("/warehouses/{id}")
    @Audited(resource = "WAREHOUSE", action = "UPDATE", resourceNo = "#request.code()")
    public ApiResponse<WarehouseView> updateWarehouse(
            @PathVariable long id,
            @Valid @RequestBody UpsertWarehouseRequest request
    ) {
        requireMasterData();
        return new ApiResponse<>(service.updateWarehouse(id, request, actorId()));
    }

    @GetMapping("/locations")
    public ApiResponse<PageResponse<LocationView>> locations(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        requireMasterData();
        return new ApiResponse<>(service.locations(
                warehouseId,
                keyword,
                status,
                page,
                pageSize
        ));
    }

    @PostMapping("/locations")
    @Audited(resource = "LOCATION", action = "CREATE", resourceNo = "#result.data().code()")
    public ApiResponse<LocationView> createLocation(
            @Valid @RequestBody UpsertLocationRequest request
    ) {
        requireMasterData();
        return new ApiResponse<>(service.createLocation(request, actorId()));
    }

    @PutMapping("/locations/{id}")
    @Audited(resource = "LOCATION", action = "UPDATE", resourceNo = "#request.code()")
    public ApiResponse<LocationView> updateLocation(
            @PathVariable long id,
            @Valid @RequestBody UpsertLocationRequest request
    ) {
        requireMasterData();
        return new ApiResponse<>(service.updateLocation(id, request, actorId()));
    }

    @GetMapping("/products")
    public ApiResponse<PageResponse<ProductView>> products(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        requireMasterData();
        return new ApiResponse<>(service.products(keyword, status, page, pageSize));
    }

    @PostMapping("/products")
    @Audited(resource = "PRODUCT", action = "CREATE", resourceNo = "#result.data().code()")
    public ApiResponse<ProductView> createProduct(
            @Valid @RequestBody UpsertProductRequest request
    ) {
        requireMasterData();
        return new ApiResponse<>(service.createProduct(request, actorId()));
    }

    @PutMapping("/products/{id}")
    @Audited(resource = "PRODUCT", action = "UPDATE", resourceNo = "#request.code()")
    public ApiResponse<ProductView> updateProduct(
            @PathVariable long id,
            @Valid @RequestBody UpsertProductRequest request
    ) {
        requireMasterData();
        return new ApiResponse<>(service.updateProduct(id, request, actorId()));
    }

    @GetMapping("/skus")
    public ApiResponse<PageResponse<SkuView>> skus(
            @RequestParam(required = false) Long productId,
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        requireMasterData();
        return new ApiResponse<>(service.skus(
                productId,
                keyword,
                status,
                page,
                pageSize
        ));
    }

    @PostMapping("/skus")
    @Audited(resource = "SKU", action = "CREATE", resourceNo = "#result.data().code()")
    public ApiResponse<SkuView> createSku(@Valid @RequestBody UpsertSkuRequest request) {
        requireMasterData();
        return new ApiResponse<>(service.createSku(request, actorId()));
    }

    @PutMapping("/skus/{id}")
    @Audited(resource = "SKU", action = "UPDATE", resourceNo = "#request.code()")
    public ApiResponse<SkuView> updateSku(
            @PathVariable long id,
            @Valid @RequestBody UpsertSkuRequest request
    ) {
        requireMasterData();
        return new ApiResponse<>(service.updateSku(id, request, actorId()));
    }

    @GetMapping("/suppliers")
    public ApiResponse<PageResponse<SupplierView>> suppliers(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        requireSupplierManage();
        return new ApiResponse<>(service.suppliers(keyword, status, page, pageSize));
    }

    @PostMapping("/suppliers")
    @Audited(resource = "SUPPLIER", action = "CREATE", resourceNo = "#result.data().code()")
    public ApiResponse<SupplierView> createSupplier(
            @Valid @RequestBody UpsertSupplierRequest request
    ) {
        requireSupplierManage();
        return new ApiResponse<>(service.createSupplier(request, actorId()));
    }

    @PutMapping("/suppliers/{id}")
    @Audited(resource = "SUPPLIER", action = "UPDATE", resourceNo = "#request.code()")
    public ApiResponse<SupplierView> updateSupplier(
            @PathVariable long id,
            @Valid @RequestBody UpsertSupplierRequest request
    ) {
        requireSupplierManage();
        return new ApiResponse<>(service.updateSupplier(id, request, actorId()));
    }

    private void requireMasterData() {
        StpUtil.checkPermission("masterdata:manage");
    }

    private void requireSupplierManage() {
        StpUtil.checkPermission("supplier:manage");
    }

    private long actorId() {
        return StpUtil.getLoginIdAsLong();
    }
}
