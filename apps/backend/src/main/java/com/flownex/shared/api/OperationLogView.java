package com.flownex.shared.api;

import java.time.OffsetDateTime;

public record OperationLogView(
        String id,
        OffsetDateTime createdAt,
        String traceId,
        String userId,
        String username,
        String resource,
        String action,
        String resourceNo,
        String result,
        String clientIp,
        String detail
) {
}
