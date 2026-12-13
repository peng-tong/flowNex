package com.flownex.shared.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flownex.shared.infrastructure.OutboxEventMapper;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class OutboxService {

    private final OutboxEventMapper mapper;
    private final ObjectMapper objectMapper;

    public OutboxService(OutboxEventMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    public UUID append(
            String eventType,
            String aggregateType,
            String aggregateId,
            Map<String, Object> payload
    ) {
        UUID eventId = UUID.randomUUID();
        try {
            mapper.insertEvent(
                    eventId,
                    eventType,
                    aggregateType,
                    aggregateId,
                    MDC.get("traceId"),
                    objectMapper.writeValueAsString(payload)
            );
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize outbox event", exception);
        }
        return eventId;
    }
}
