package com.flownex.order.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flownex.order.application.OrderImportProcessor;
import com.flownex.shared.config.RabbitConfiguration;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class OrderImportConsumer {

    private final OrderImportProcessor processor;
    private final ObjectMapper objectMapper;

    public OrderImportConsumer(
            OrderImportProcessor processor,
            ObjectMapper objectMapper
    ) {
        this.processor = processor;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfiguration.ORDER_IMPORT_QUEUE)
    public void consume(Message message) throws IOException {
        String messageId = message.getMessageProperties().getMessageId();
        if (messageId == null || messageId.isBlank()) {
            throw new IllegalArgumentException("Import message id is missing");
        }
        JsonNode payload = objectMapper.readTree(
                new String(message.getBody(), StandardCharsets.UTF_8)
        );
        long batchId = Long.parseLong(payload.path("batchId").asText());
        processor.process(UUID.fromString(messageId), batchId);
    }
}
