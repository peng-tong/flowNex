package com.flownex.procurement.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.procurement.api.ProcurementDtos.CreatePurchaseOrderRequest;
import com.flownex.procurement.api.ProcurementDtos.ReceivePurchaseOrderRequest;
import com.flownex.procurement.api.ProcurementDtos.RejectPurchaseOrderRequest;
import com.flownex.procurement.application.ProcurementService;
import com.flownex.shared.audit.Audited;
import com.flownex.procurement.domain.ProcurementViews.PurchaseOrderDetail;
import com.flownex.procurement.domain.ProcurementViews.PurchaseOrderSummary;
import com.flownex.procurement.domain.ProcurementViews.PurchaseReceiptResult;
import com.flownex.shared.api.ApiResponse;
import com.flownex.shared.api.BusinessException;
import com.flownex.shared.api.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/purchase-orders")
public class ProcurementController {

    private final ProcurementService service;

    public ProcurementController(ProcurementService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResponse<PurchaseOrderSummary>> list(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        StpUtil.checkPermission("purchase:view");
        return new ApiResponse<>(service.purchaseOrders(
                keyword,
                status,
                page,
                pageSize
        ));
    }

    @GetMapping("/{id}")
    public ApiResponse<PurchaseOrderDetail> detail(@PathVariable long id) {
        StpUtil.checkPermission("purchase:view");
        return new ApiResponse<>(service.detail(id));
    }

    @PostMapping
    @Audited(resource = "PURCHASE_ORDER", action = "CREATE", resourceNo = "#result.data().orderNo()")
    public ApiResponse<PurchaseOrderDetail> create(
            @Valid @RequestBody CreatePurchaseOrderRequest request
    ) {
        StpUtil.checkPermission("purchase:create");
        return new ApiResponse<>(service.create(request, actorId()));
    }

    @PostMapping("/{id}/submit")
    @Audited(resource = "PURCHASE_ORDER", action = "SUBMIT", resourceNo = "#result.data().orderNo()")
    public ApiResponse<PurchaseOrderDetail> submit(@PathVariable long id) {
        StpUtil.checkPermission("purchase:submit");
        return new ApiResponse<>(service.submit(id, actorId()));
    }

    @PostMapping("/{id}/withdraw")
    @Audited(resource = "PURCHASE_ORDER", action = "WITHDRAW", resourceNo = "#result.data().orderNo()")
    public ApiResponse<PurchaseOrderDetail> withdraw(@PathVariable long id) {
        StpUtil.checkPermission("purchase:submit");
        return new ApiResponse<>(service.withdraw(id, actorId()));
    }

    @PostMapping("/{id}/approve")
    @Audited(resource = "PURCHASE_ORDER", action = "APPROVE", resourceNo = "#result.data().orderNo()")
    public ApiResponse<PurchaseOrderDetail> approve(@PathVariable long id) {
        StpUtil.checkPermission("purchase:approve");
        return new ApiResponse<>(service.approve(id, actorId()));
    }

    @PostMapping("/{id}/reject")
    @Audited(resource = "PURCHASE_ORDER", action = "REJECT", resourceNo = "#result.data().orderNo()")
    public ApiResponse<PurchaseOrderDetail> reject(
            @PathVariable long id,
            @Valid @RequestBody RejectPurchaseOrderRequest request
    ) {
        StpUtil.checkPermission("purchase:approve");
        return new ApiResponse<>(service.reject(id, request.reason(), actorId()));
    }

    @PostMapping("/{id}/cancel")
    @Audited(resource = "PURCHASE_ORDER", action = "CANCEL", resourceNo = "#result.data().orderNo()")
    public ApiResponse<PurchaseOrderDetail> cancel(@PathVariable long id) {
        if (!StpUtil.hasPermission("purchase:create")
                && !StpUtil.hasPermission("purchase:approve")) {
            throw BusinessException.forbidden(
                    "AUTH_PERMISSION_DENIED",
                    "Permission denied"
            );
        }
        return new ApiResponse<>(service.cancel(id, actorId()));
    }

    @PostMapping("/{id}/receipts")
    @Audited(resource = "PURCHASE_ORDER", action = "RECEIVE", resourceNo = "#result.data().receiptNo()")
    public ApiResponse<PurchaseReceiptResult> receive(
            @PathVariable long id,
            @Valid @RequestBody ReceivePurchaseOrderRequest request
    ) {
        StpUtil.checkPermission("purchase:receive");
        return new ApiResponse<>(service.receive(id, request, actorId()));
    }

    private long actorId() {
        return StpUtil.getLoginIdAsLong();
    }
}
