package com.flownex.order.domain;

import java.util.List;

public final class OrderImportViews {

    private OrderImportViews() {
    }

    public record ImportBatchView(
            String id,
            String fileName,
            String status,
            long totalRows,
            long successRows,
            long failedRows,
            String errorSummary,
            String createdAt
    ) {
    }

    public record ImportErrorView(
            String id,
            int lineNumber,
            String errorCode,
            String errorMessage,
            String maskedContent
    ) {
    }

    public record ImportBatchDetail(
            ImportBatchView batch,
            List<ImportErrorView> errors
    ) {
    }
}
