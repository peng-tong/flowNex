package com.flownex.order.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.order.application.OrderImportService;
import com.flownex.order.domain.OrderImportViews.ImportBatchDetail;
import com.flownex.order.domain.OrderImportViews.ImportBatchView;
import com.flownex.shared.api.ApiResponse;
import com.flownex.shared.audit.Audited;
import com.flownex.shared.api.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Validated
@RestController
@RequestMapping("/api/v1/orders/imports")
public class OrderImportController {

    private final OrderImportService service;

    public OrderImportController(OrderImportService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResponse<ImportBatchView>> batches(
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        StpUtil.checkPermission("order:view");
        return new ApiResponse<>(service.batches(status, page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<ImportBatchDetail> detail(@PathVariable long id) {
        StpUtil.checkPermission("order:view");
        return new ApiResponse<>(service.detail(id));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Audited(resource = "ORDER_IMPORT", action = "UPLOAD", resourceNo = "#result.data().fileName()")
    public ApiResponse<ImportBatchView> upload(
            @RequestPart("file") MultipartFile file
    ) {
        StpUtil.checkPermission("order:create");
        return new ApiResponse<>(service.upload(file, actorId()));
    }

    private long actorId() {
        return StpUtil.getLoginIdAsLong();
    }
}
