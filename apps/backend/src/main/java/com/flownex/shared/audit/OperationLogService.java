package com.flownex.shared.audit;

import com.flownex.shared.api.BusinessException;
import com.flownex.shared.api.OperationLogView;
import com.flownex.shared.api.PageResponse;
import com.flownex.shared.infrastructure.OperationLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.regex.Pattern;

@Service
public class OperationLogService {

    private static final Logger LOG = LoggerFactory.getLogger(OperationLogService.class);
    private static final int MAX_DETAIL_LENGTH = 4000;
    private static final Pattern TIMESTAMP_FILTER =
            Pattern.compile("^\\d{4}-\\d{2}-\\d{2}([Tt ].*)?$");

    private final OperationLogMapper mapper;
    private final TransactionTemplate auditTransaction;

    public OperationLogService(
            OperationLogMapper mapper,
            PlatformTransactionManager transactionManager
    ) {
        this.mapper = mapper;
        this.auditTransaction = new TransactionTemplate(transactionManager);
        this.auditTransaction.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );
    }

    public void record(OperationLogEntry entry) {
        OperationLogEntry normalized = new OperationLogEntry(
                truncate(entry.traceId(), 100),
                entry.userId(),
                truncate(entry.username(), 64),
                truncate(entry.resource(), 100),
                truncate(entry.action(), 100),
                truncate(entry.resourceNo(), 100),
                entry.result(),
                truncate(entry.clientIp(), 64),
                truncate(entry.detail(), MAX_DETAIL_LENGTH)
        );
        try {
            auditTransaction.executeWithoutResult(status -> mapper.insert(
                    normalized.traceId(),
                    normalized.userId(),
                    normalized.username(),
                    normalized.resource(),
                    normalized.action(),
                    normalized.resourceNo(),
                    normalized.result(),
                    normalized.clientIp(),
                    normalized.detail()
            ));
        } catch (RuntimeException exception) {
            LOG.warn(
                    "Failed to persist operation log {} {}",
                    normalized.resource(),
                    normalized.action(),
                    exception
            );
        }
    }

    public PageResponse<OperationLogView> search(
            String keyword,
            String resource,
            String action,
            String result,
            String from,
            String to,
            int page,
            int pageSize
    ) {
        String normalizedKeyword = normalize(keyword);
        String normalizedResource = normalize(resource);
        String normalizedAction = normalize(action);
        String normalizedResult = normalize(result);
        String normalizedFrom = normalizeTimestamp(from);
        String normalizedTo = normalizeTimestamp(to);

        return new PageResponse<>(
                mapper.findLogs(
                        normalizedKeyword,
                        normalizedResource,
                        normalizedAction,
                        normalizedResult,
                        normalizedFrom,
                        normalizedTo,
                        pageSize,
                        (page - 1) * pageSize
                ),
                mapper.countLogs(
                        normalizedKeyword,
                        normalizedResource,
                        normalizedAction,
                        normalizedResult,
                        normalizedFrom,
                        normalizedTo
                ),
                page,
                pageSize
        );
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizeTimestamp(String value) {
        String normalized = normalize(value);
        if (normalized.isEmpty()) {
            return "";
        }
        if (!TIMESTAMP_FILTER.matcher(normalized).matches()) {
            throw BusinessException.badRequest(
                    "OPERATION_LOG_FILTER_INVALID",
                    "Time filter must be an ISO-8601 date or timestamp"
            );
        }
        return normalized;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
