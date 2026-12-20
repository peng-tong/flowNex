package com.flownex.shared.audit;

public record OperationLogEntry(
        String traceId,
        Long userId,
        String username,
        String resource,
        String action,
        String resourceNo,
        String result,
        String clientIp,
        String detail
) {
}
