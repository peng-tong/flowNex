package com.flownex.shared.application;

import com.flownex.shared.config.RabbitConfiguration;
import com.flownex.shared.infrastructure.OutboxEventMapper;
import com.flownex.shared.infrastructure.OutboxEventMapper.PendingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;

@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventMapper mapper;
    private final RabbitTemplate rabbitTemplate;

    public OutboxPublisher(OutboxEventMapper mapper, RabbitTemplate rabbitTemplate) {
        this.mapper = mapper;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelay = 2000L)
    @Transactional
    public void publishPendingEvents() {
        for (PendingEvent event : mapper.lockPendingEvents(20)) {
            try {
                rabbitTemplate.send(
                        RabbitConfiguration.DOMAIN_EXCHANGE,
                        event.eventType(),
                        MessageBuilder
                                .withBody(event.payload().getBytes(StandardCharsets.UTF_8))
                                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                                .setContentEncoding(StandardCharsets.UTF_8.name())
                                .setMessageId(event.eventId().toString())
                                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                                .build()
                );
                mapper.markPublished(event.id());
            } catch (RuntimeException exception) {
                log.error("Failed to publish outbox event {}", event.eventId(), exception);
                mapper.markFailed(
                        event.id(),
                        OffsetDateTime.now().plusSeconds(Math.max(5, event.retryCount() + 1) * 5L)
                );
            }
        }
    }
}
