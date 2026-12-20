package com.flownex.order.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.order.api.OrderDtos.CreateOrderRequest;
import com.flownex.order.api.OrderDtos.SimulateOrderRequest;
import com.flownex.order.application.OrderService;
import com.flownex.order.domain.OrderViews.OrderDetail;
import com.flownex.order.domain.OrderViews.OrderSummary;
import com.flownex.shared.api.ApiResponse;
import com.flownex.shared.audit.Audited;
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
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResponse<OrderSummary>> list(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "") String channelCode,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        StpUtil.checkPermission("order:view");
        return new ApiResponse<>(service.orders(
                keyword,
                status,
                channelCode,
                page,
                pageSize
        ));
    }

    @GetMapping("/{id}")
    public ApiResponse<OrderDetail> detail(@PathVariable long id) {
        StpUtil.checkPermission("order:view");
        return new ApiResponse<>(service.detail(id));
    }

    @PostMapping
    @Audited(resource = "ORDER", action = "CREATE", resourceNo = "#result.data().orderNo()")
    public ApiResponse<OrderDetail> create(
            @Valid @RequestBody CreateOrderRequest request
    ) {
        StpUtil.checkPermission("order:create");
        return new ApiResponse<>(service.createManual(request, actorId()));
    }

    @PostMapping("/simulate")
    @Audited(resource = "ORDER", action = "SIMULATE", resourceNo = "#result.data().orderNo()")
    public ApiResponse<OrderDetail> simulate(
            @Valid @RequestBody SimulateOrderRequest request
    ) {
        StpUtil.checkPermission("order:create");
        return new ApiResponse<>(service.createSimulated(request, actorId()));
    }

    @PostMapping("/{id}/allocate")
    @Audited(resource = "ORDER", action = "ALLOCATE", resourceNo = "#result.data().orderNo()")
    public ApiResponse<OrderDetail> allocate(@PathVariable long id) {
        StpUtil.checkPermission("order:allocate");
        return new ApiResponse<>(service.allocate(id, actorId()));
    }

    @PostMapping("/{id}/cancel")
    @Audited(resource = "ORDER", action = "CANCEL", resourceNo = "#result.data().orderNo()")
    public ApiResponse<OrderDetail> cancel(@PathVariable long id) {
        StpUtil.checkPermission("order:cancel");
        return new ApiResponse<>(service.cancel(id, actorId()));
    }

    private long actorId() {
        return StpUtil.getLoginIdAsLong();
    }
}
