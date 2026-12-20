package com.flownex.shared.api;

import cn.dev33.satoken.stp.StpUtil;
import com.flownex.shared.audit.OperationLogService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operation-logs")
public class OperationLogController {

    private final OperationLogService operationLogService;

    public OperationLogController(OperationLogService operationLogService) {
        this.operationLogService = operationLogService;
    }

    @GetMapping
    public ApiResponse<PageResponse<OperationLogView>> logs(
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "") String resource,
            @RequestParam(defaultValue = "") String action,
            @RequestParam(defaultValue = "") String result,
            @RequestParam(name = "from", defaultValue = "") String from,
            @RequestParam(name = "to", defaultValue = "") String to,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize
    ) {
        StpUtil.checkPermission("operation:audit");
        return new ApiResponse<>(operationLogService.search(
                keyword,
                resource,
                action,
                result,
                from,
                to,
                page,
                pageSize
        ));
    }
}
