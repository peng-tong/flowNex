package com.flownex.fulfillment.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.fulfillment.api.FulfillmentDtos.CompletePickTaskRequest;
import com.flownex.fulfillment.api.FulfillmentDtos.ShipOrderRequest;
import com.flownex.fulfillment.application.FulfillmentService;
import com.flownex.fulfillment.domain.FulfillmentViews.PickTaskView;
import com.flownex.fulfillment.domain.FulfillmentViews.ShipmentView;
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
@RequestMapping("/api/v1")
public class FulfillmentController {

    private final FulfillmentService service;

    public FulfillmentController(FulfillmentService service) {
        this.service = service;
    }

    @GetMapping("/pick-tasks")
    public ApiResponse<PageResponse<PickTaskView>> pickTasks(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        StpUtil.checkPermission("fulfillment:pick");
        return new ApiResponse<>(service.pickTasks(
                keyword,
                status,
                page,
                pageSize
        ));
    }

    @PostMapping("/pick-tasks/{id}/start")
    @Audited(resource = "PICK_TASK", action = "START", resourceNo = "#result.data().taskNo()")
    public ApiResponse<PickTaskView> startPickTask(@PathVariable long id) {
        StpUtil.checkPermission("fulfillment:pick");
        return new ApiResponse<>(service.startPickTask(id, actorId()));
    }

    @PostMapping("/pick-tasks/{id}/complete")
    @Audited(resource = "PICK_TASK", action = "COMPLETE", resourceNo = "#result.data().taskNo()")
    public ApiResponse<PickTaskView> completePickTask(
            @PathVariable long id,
            @Valid @RequestBody CompletePickTaskRequest request
    ) {
        StpUtil.checkPermission("fulfillment:pick");
        return new ApiResponse<>(service.completePickTask(
                id,
                request.pickedQty(),
                actorId()
        ));
    }

    @PostMapping("/orders/{id}/ship")
    @Audited(resource = "SHIPMENT", action = "CREATE", resourceNo = "#result.data().shipmentNo()")
    public ApiResponse<ShipmentView> ship(
            @PathVariable long id,
            @Valid @RequestBody ShipOrderRequest request
    ) {
        StpUtil.checkPermission("fulfillment:ship");
        return new ApiResponse<>(service.ship(id, request, actorId()));
    }

    @GetMapping("/shipments")
    public ApiResponse<PageResponse<ShipmentView>> shipments(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        StpUtil.checkPermission("fulfillment:ship");
        return new ApiResponse<>(service.shipments(page, pageSize));
    }

    private long actorId() {
        return StpUtil.getLoginIdAsLong();
    }
}
