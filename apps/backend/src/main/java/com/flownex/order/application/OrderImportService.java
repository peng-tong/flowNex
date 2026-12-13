package com.flownex.order.application;

import com.flownex.order.domain.OrderImportViews.ImportBatchDetail;
import com.flownex.order.domain.OrderImportViews.ImportBatchView;
import com.flownex.order.infrastructure.OrderImportMapper;
import com.flownex.shared.api.BusinessException;
import com.flownex.shared.api.PageResponse;
import com.flownex.shared.application.OutboxService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class OrderImportService {

    private final OrderImportMapper mapper;
    private final OrderImportProperties properties;
    private final OutboxService outboxService;

    public OrderImportService(
            OrderImportMapper mapper,
            OrderImportProperties properties,
            OutboxService outboxService
    ) {
        this.mapper = mapper;
        this.properties = properties;
        this.outboxService = outboxService;
    }

    public PageResponse<ImportBatchView> batches(
            String status,
            int page,
            int pageSize
    ) {
        String normalizedStatus = status == null
                ? ""
                : status.trim().toUpperCase(Locale.ROOT);
        return new PageResponse<>(
                mapper.findBatches(
                        normalizedStatus,
                        pageSize,
                        offset(page, pageSize)
                ),
                mapper.countBatches(normalizedStatus),
                page,
                pageSize
        );
    }

    public ImportBatchDetail detail(long id) {
        ImportBatchView batch = mapper.findBatch(id)
                .orElseThrow(() -> BusinessException.notFound(
                        "IMPORT_BATCH_NOT_FOUND",
                        "Import batch does not exist"
                ));
        return new ImportBatchDetail(batch, mapper.findErrors(id));
    }

    @Transactional
    public ImportBatchView upload(MultipartFile file, long actorId) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest(
                    "IMPORT_FILE_REQUIRED",
                    "A non-empty CSV file is required"
            );
        }
        if (file.getSize() > properties.getMaxBytes()) {
            throw BusinessException.badRequest(
                    "IMPORT_FILE_TOO_LARGE",
                    "CSV file exceeds the configured size limit"
            );
        }

        String originalName = safeFileName(file.getOriginalFilename());
        if (!originalName.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw BusinessException.badRequest(
                    "IMPORT_FILE_TYPE_INVALID",
                    "Only UTF-8 CSV files are supported"
            );
        }

        Path directory = properties.getDirectory();
        String storedName = UUID.randomUUID() + ".csv";
        Path target = directory.resolve(storedName).normalize();
        if (!target.startsWith(directory)) {
            throw BusinessException.badRequest(
                    "IMPORT_FILE_NAME_INVALID",
                    "Invalid import file name"
            );
        }

        try {
            Files.createDirectories(directory);
            Files.copy(
                    file.getInputStream(),
                    target,
                    StandardCopyOption.REPLACE_EXISTING
            );
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to store CSV import file", exception);
        }

        try {
            String storagePath = target.toAbsolutePath().toString();
            mapper.insertBatch(originalName, storagePath, actorId);
            long batchId = mapper.findBatchIdByStoragePath(storagePath);
            outboxService.append(
                    "order.import.requested",
                    "ORDER_IMPORT",
                    Long.toString(batchId),
                    Map.of(
                            "batchId", Long.toString(batchId),
                            "fileName", originalName
                    )
            );
            return mapper.findBatch(batchId).orElseThrow();
        } catch (RuntimeException exception) {
            deleteQuietly(target);
            throw exception;
        }
    }

    private String safeFileName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            throw BusinessException.badRequest(
                    "IMPORT_FILE_NAME_INVALID",
                    "CSV file name is required"
            );
        }
        return Path.of(originalName)
                .getFileName()
                .toString()
                .replaceAll("[\\r\\n\\\\/]", "_");
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // The database remains the source of truth for batch status.
        }
    }

    private int offset(int page, int pageSize) {
        return (page - 1) * pageSize;
    }
}
