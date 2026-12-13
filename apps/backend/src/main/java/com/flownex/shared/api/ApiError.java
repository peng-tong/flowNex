package com.flownex.shared.api;

import java.util.List;

public record ApiError(
        String code,
        String message,
        List<FieldErrorItem> fieldErrors,
        String traceId
) {
}
