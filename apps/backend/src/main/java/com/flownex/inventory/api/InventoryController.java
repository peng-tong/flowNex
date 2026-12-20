package com.flownex.inventory.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.inventory.api.InventoryDtos.CreateAdjustmentRequest;
import com.flownex.inventory.application.InventoryService;
import com.flownex.inventory.domain.InventoryViews.AdjustmentView;
import com.flownex.inventory.domain.InventoryViews.LedgerView;
import com.flownex.inventory.domain.InventoryViews.StockView;
import com.flownex.shared.api.ApiResponse;
import com.flownex.shared.audit.Audited;
import com.flownex.shared.api.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService service;

    public InventoryController(InventoryService service) {
        this.service = service;
    }

    @GetMapping("/stocks")
    public ApiResponse<PageResponse<StockView>> stocks(
            @RequestParam(required = false) Long skuId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long locationId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        StpUtil.checkPermission("inventory:view");
        return new ApiResponse<>(service.stocks(
                skuId,
                warehouseId,
                locationId,
                page,
                pageSize
        ));
    }

    @GetMapping("/ledger")
    public ApiResponse<PageResponse<LedgerView>> ledger(
            @RequestParam(required = false) Long skuId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long locationId,
            @RequestParam(defaultValue = "") String ledgerType,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        StpUtil.checkPermission("inventory:view");
        return new ApiResponse<>(service.ledger(
                skuId,
                warehouseId,
                locationId,
                ledgerType,
                page,
                pageSize
        ));
    }

    @GetMapping("/adjustments")
    public ApiResponse<PageResponse<AdjustmentView>> adjustments(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        StpUtil.checkPermission("inventory:adjust");
        return new ApiResponse<>(service.adjustments(page, pageSize));
    }

    @PostMapping("/adjustments")
    @Audited(resource = "INVENTORY_ADJUSTMENT", action = "CREATE", resourceNo = "#result.data().adjustmentNo()")
    public ApiResponse<AdjustmentView> createAdjustment(
            @Valid @RequestBody CreateAdjustmentRequest request
    ) {
        StpUtil.checkPermission("inventory:adjust");
        return new ApiResponse<>(service.createAdjustment(
                request,
                StpUtil.getLoginIdAsLong()
        ));
    }
}
