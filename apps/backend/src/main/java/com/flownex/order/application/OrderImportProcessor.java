package com.flownex.order.application;

import com.flownex.order.api.OrderDtos.CreateOrderLine;
import com.flownex.order.infrastructure.OrderImportMapper;
import com.flownex.order.infrastructure.OrderImportMapper.BatchContext;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class OrderImportProcessor {

    static final String CONSUMER_NAME = "order-csv-import-v1";

    private static final List<String> REQUIRED_HEADERS = List.of(
            "channel_code",
            "external_order_no",
            "recipient_name",
            "recipient_phone",
            "shipping_address",
            "sku_code",
            "ordered_qty",
            "unit_price"
    );

    private final OrderImportMapper mapper;
    private final OrderService orderService;
    private final OrderImportProperties properties;

    public OrderImportProcessor(
            OrderImportMapper mapper,
            OrderService orderService,
            OrderImportProperties properties
    ) {
        this.mapper = mapper;
        this.orderService = orderService;
        this.properties = properties;
    }

    @Transactional
    public void process(UUID messageId, long batchId) {
        if (mapper.markConsumed(messageId, CONSUMER_NAME) == 0) {
            return;
        }

        BatchContext batch = mapper.lockBatch(batchId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Import batch does not exist: " + batchId
                ));
        if (!"PENDING".equals(batch.status())) {
            return;
        }

        mapper.markProcessing(batchId);
        try {
            ImportResult result = importFile(Path.of(batch.storagePath()), batch);
            persistErrors(batchId, batch.createdBy(), result.errors());
            mapper.updateResult(
                    batchId,
                    result.status(),
                    result.totalRows(),
                    result.successRows(),
                    result.failedRows(),
                    result.errorSummary()
            );
        } catch (ImportValidationException exception) {
            mapper.updateResult(
                    batchId,
                    "FAILED",
                    exception.totalRows(),
                    0,
                    exception.totalRows(),
                    exception.getMessage()
            );
        } catch (IOException exception) {
            mapper.updateResult(
                    batchId,
                    "FAILED",
                    0,
                    0,
                    0,
                    "Unable to read the CSV file"
            );
        }
    }

    private ImportResult importFile(Path path, BatchContext batch) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new ImportValidationException("CSV import file is missing", 0);
        }

        LinkedHashMap<OrderKey, OrderDraft> orders = new LinkedHashMap<>();
        List<ImportErrorDraft> errors = new ArrayList<>();
        Set<Integer> failedLines = new LinkedHashSet<>();

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .get();

        int totalRows = 0;
        try (
                Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
                CSVParser parser = format.parse(reader)
        ) {
            validateHeaders(parser.getHeaderNames());
            for (CSVRecord record : parser) {
                totalRows++;
                if (totalRows > properties.getMaxRows()) {
                    throw new ImportValidationException(
                            "CSV file exceeds the maximum of "
                                    + properties.getMaxRows()
                                    + " data rows",
                            totalRows
                    );
                }

                Map<String, String> values = normalizedValues(parser, record);
                int lineNumber = Math.toIntExact(record.getRecordNumber() + 1);
                ParsedRow row = parseRow(values, lineNumber);
                if (!row.errors().isEmpty()) {
                    errors.addAll(row.errors());
                    failedLines.add(lineNumber);
                    continue;
                }

                OrderKey key = new OrderKey(row.channelCode(), row.externalOrderNo());
                OrderDraft draft = orders.computeIfAbsent(
                        key,
                        ignored -> new OrderDraft(
                                row.channelCode(),
                                row.externalOrderNo(),
                                row.recipientName(),
                                row.recipientPhone(),
                                row.shippingAddress(),
                                firstNonBlank(row.remark(), null)
                        )
                );

                if (!draft.matches(row)) {
                    errors.add(new ImportErrorDraft(
                            lineNumber,
                            "ORDER_IMPORT_HEADER_MISMATCH",
                            "Rows for the same order must use identical recipient and address values",
                            masked(row)
                    ));
                    failedLines.add(lineNumber);
                    draft.invalid = true;
                    continue;
                }

                Long skuId = mapper.findActiveSkuIdByCode(row.skuCode()).orElse(null);
                if (skuId == null) {
                    errors.add(new ImportErrorDraft(
                            lineNumber,
                            "SKU_NOT_FOUND",
                            "SKU code does not exist or is inactive",
                            masked(row)
                    ));
                    failedLines.add(lineNumber);
                    draft.invalid = true;
                    continue;
                }
                if (!draft.skuCodes.add(row.skuCode())) {
                    errors.add(new ImportErrorDraft(
                            lineNumber,
                            "ORDER_SKU_DUPLICATE",
                            "A SKU can appear only once in an order",
                            masked(row)
                    ));
                    failedLines.add(lineNumber);
                    draft.invalid = true;
                    continue;
                }

                draft.lines.add(new ParsedLine(lineNumber, skuId, row));
            }
        }

        int successRows = 0;
        for (Map.Entry<OrderKey, OrderDraft> entry : orders.entrySet()) {
            OrderDraft draft = entry.getValue();
            if (mapper.orderExists(entry.getKey().channelCode(), entry.getKey().externalOrderNo())) {
                for (ParsedLine line : draft.lines) {
                    errors.add(new ImportErrorDraft(
                            line.lineNumber(),
                            "ORDER_DUPLICATE",
                            "The channel and external order number already exist",
                            masked(line.row())
                    ));
                    failedLines.add(line.lineNumber());
                }
                draft.invalid = true;
            }
            if (draft.invalid) {
                for (ParsedLine line : draft.lines) {
                    if (failedLines.add(line.lineNumber())) {
                        errors.add(new ImportErrorDraft(
                                line.lineNumber(),
                                "ORDER_IMPORT_REJECTED",
                                "Another row in the same order failed validation",
                                masked(line.row())
                        ));
                    }
                }
                continue;
            }

            List<CreateOrderLine> lines = draft.lines.stream()
                    .map(line -> new CreateOrderLine(
                            Long.toString(line.skuId()),
                            line.row().quantity(),
                            line.row().unitPrice()
                    ))
                    .toList();
            orderService.createImported(
                    draft.channelCode,
                    draft.externalOrderNo,
                    draft.recipientName,
                    draft.recipientPhone,
                    draft.shippingAddress,
                    draft.remark,
                    lines,
                    batch.createdBy()
            );
            successRows += draft.lines.size();
        }

        int failedRows = failedLines.size();
        String status;
        if (failedRows == 0 && successRows > 0) {
            status = "SUCCEEDED";
        } else if (successRows > 0) {
            status = "PARTIAL_FAILED";
        } else {
            status = "FAILED";
        }
        String summary = errors.isEmpty()
                ? null
                : errors.stream()
                        .limit(3)
                        .map(error -> "L" + error.lineNumber() + " " + error.message())
                        .reduce((left, right) -> left + "; " + right)
                        .orElse(null);
        if (summary != null && summary.length() > 1000) {
            summary = summary.substring(0, 1000);
        }
        return new ImportResult(
                status,
                totalRows,
                successRows,
                failedRows,
                summary,
                errors
        );
    }

    private ParsedRow parseRow(Map<String, String> values, int lineNumber) {
        List<ImportErrorDraft> errors = new ArrayList<>();
        String channelCode = upper(values.get("channel_code"));
        String externalOrderNo = values.get("external_order_no");
        String recipientName = values.get("recipient_name");
        String recipientPhone = values.get("recipient_phone");
        String shippingAddress = values.get("shipping_address");
        String skuCode = values.get("sku_code");
        String remark = values.get("remark");

        require(errors, lineNumber, channelCode, "channel_code", 40, "Channel code");
        require(errors, lineNumber, externalOrderNo, "external_order_no", 100, "External order number");
        require(errors, lineNumber, recipientName, "recipient_name", 100, "Recipient name");
        require(errors, lineNumber, recipientPhone, "recipient_phone", 50, "Recipient phone");
        require(errors, lineNumber, shippingAddress, "shipping_address", 500, "Shipping address");
        require(errors, lineNumber, skuCode, "sku_code", 64, "SKU code");
        if (remark != null && remark.length() > 500) {
            errors.add(error(
                    lineNumber,
                    "IMPORT_FIELD_TOO_LONG",
                    "Remark cannot exceed 500 characters",
                    masked(channelCode, externalOrderNo, skuCode)
            ));
        }

        Long quantity = parsePositiveLong(
                errors,
                lineNumber,
                values.get("ordered_qty"),
                "ordered_qty",
                "Ordered quantity must be a positive integer",
                masked(channelCode, externalOrderNo, skuCode)
        );
        BigDecimal unitPrice = parsePrice(
                errors,
                lineNumber,
                values.get("unit_price"),
                masked(channelCode, externalOrderNo, skuCode)
        );

        return new ParsedRow(
                lineNumber,
                channelCode,
                externalOrderNo,
                recipientName,
                recipientPhone,
                shippingAddress,
                remark,
                skuCode,
                quantity,
                unitPrice,
                errors
        );
    }

    private void validateHeaders(List<String> rawHeaders) throws ImportValidationException {
        Set<String> headers = new HashSet<>();
        for (String rawHeader : rawHeaders) {
            headers.add(normalizeHeader(rawHeader));
        }
        List<String> missing = REQUIRED_HEADERS.stream()
                .filter(header -> !headers.contains(header))
                .toList();
        if (!missing.isEmpty()) {
            throw new ImportValidationException(
                    "CSV is missing required columns: " + String.join(", ", missing),
                    0
            );
        }
    }

    private Map<String, String> normalizedValues(
            CSVParser parser,
            CSVRecord record
    ) {
        Map<String, String> values = new HashMap<>();
        for (String rawHeader : parser.getHeaderNames()) {
            values.put(normalizeHeader(rawHeader), record.get(rawHeader));
        }
        return values;
    }

    private String normalizeHeader(String header) {
        return header == null
                ? ""
                : header.replace("\uFEFF", "").trim().toLowerCase(Locale.ROOT);
    }

    private Long parsePositiveLong(
            List<ImportErrorDraft> errors,
            int lineNumber,
            String value,
            String field,
            String message,
            String maskedContent
    ) {
        try {
            long parsed = Long.parseLong(requireValue(value, field));
            if (parsed <= 0) {
                throw new NumberFormatException();
            }
            return parsed;
        } catch (IllegalArgumentException exception) {
            errors.add(error(
                    lineNumber,
                    "IMPORT_INTEGER_INVALID",
                    message,
                    maskedContent
            ));
            return null;
        }
    }

    private BigDecimal parsePrice(
            List<ImportErrorDraft> errors,
            int lineNumber,
            String value,
            String maskedContent
    ) {
        try {
            BigDecimal price = new BigDecimal(requireValue(value, "unit_price"));
            if (price.signum() < 0) {
                throw new NumberFormatException();
            }
            return price.setScale(2, RoundingMode.HALF_UP);
        } catch (IllegalArgumentException exception) {
            errors.add(error(
                    lineNumber,
                    "IMPORT_PRICE_INVALID",
                    "Unit price must be a non-negative number",
                    maskedContent
            ));
            return null;
        }
    }

    private void require(
            List<ImportErrorDraft> errors,
            int lineNumber,
            String value,
            String field,
            int maxLength,
            String label
    ) {
        if (value == null || value.isBlank()) {
            errors.add(error(
                    lineNumber,
                    "IMPORT_REQUIRED_FIELD_MISSING",
                    label + " is required",
                    maskedContent(field)
            ));
        } else if (value.trim().length() > maxLength) {
            errors.add(error(
                    lineNumber,
                    "IMPORT_FIELD_TOO_LONG",
                    label + " cannot exceed " + maxLength + " characters",
                    maskedContent(field)
            ));
        }
    }

    private String requireValue(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }

    private ImportErrorDraft error(
            int lineNumber,
            String code,
            String message,
            String maskedContent
    ) {
        return new ImportErrorDraft(lineNumber, code, message, maskedContent);
    }

    private void persistErrors(
            long batchId,
            long actorId,
            List<ImportErrorDraft> errors
    ) {
        for (ImportErrorDraft error : errors) {
            mapper.insertError(
                    batchId,
                    error.lineNumber(),
                    error.code(),
                    error.message(),
                    error.maskedContent(),
                    actorId
            );
        }
    }

    private String masked(ParsedRow row) {
        return masked(row.channelCode(), row.externalOrderNo(), row.skuCode());
    }

    private String masked(String channelCode, String externalOrderNo, String skuCode) {
        return "channel=" + nullToBlank(channelCode)
                + ",external=" + nullToBlank(externalOrderNo)
                + ",sku=" + nullToBlank(skuCode);
    }

    private String maskedContent(String field) {
        return "field=" + field;
    }

    private String upper(String value) {
        return value == null || value.isBlank()
                ? null
                : value.trim().toUpperCase(Locale.ROOT);
    }

    private String firstNonBlank(String first, String fallback) {
        return first == null || first.isBlank() ? fallback : first.trim();
    }

    private String nullToBlank(String value) {
        return value == null ? "" : value;
    }

    private record OrderKey(String channelCode, String externalOrderNo) {
    }

    private static final class OrderDraft {

        private final String channelCode;
        private final String externalOrderNo;
        private final String recipientName;
        private final String recipientPhone;
        private final String shippingAddress;
        private final String remark;
        private final List<ParsedLine> lines = new ArrayList<>();
        private final Set<String> skuCodes = new HashSet<>();
        private boolean invalid;

        private OrderDraft(
                String channelCode,
                String externalOrderNo,
                String recipientName,
                String recipientPhone,
                String shippingAddress,
                String remark
        ) {
            this.channelCode = channelCode;
            this.externalOrderNo = externalOrderNo;
            this.recipientName = recipientName;
            this.recipientPhone = recipientPhone;
            this.shippingAddress = shippingAddress;
            this.remark = remark;
        }

        private boolean matches(ParsedRow row) {
            return recipientName.equals(row.recipientName())
                    && recipientPhone.equals(row.recipientPhone())
                    && shippingAddress.equals(row.shippingAddress());
        }
    }

    private record ParsedLine(int lineNumber, long skuId, ParsedRow row) {
    }

    private record ParsedRow(
            int lineNumber,
            String channelCode,
            String externalOrderNo,
            String recipientName,
            String recipientPhone,
            String shippingAddress,
            String remark,
            String skuCode,
            Long quantity,
            BigDecimal unitPrice,
            List<ImportErrorDraft> errors
    ) {
    }

    private record ImportErrorDraft(
            int lineNumber,
            String code,
            String message,
            String maskedContent
    ) {
    }

    private record ImportResult(
            String status,
            int totalRows,
            int successRows,
            int failedRows,
            String errorSummary,
            List<ImportErrorDraft> errors
    ) {
    }

    private static final class ImportValidationException extends IOException {

        private final int totalRows;

        private ImportValidationException(String message, int totalRows) {
            super(message);
            this.totalRows = totalRows;
        }

        private int totalRows() {
            return totalRows;
        }
    }
}
