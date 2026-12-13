package com.flownex.shared.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class RabbitConfiguration {

    public static final String DOMAIN_EXCHANGE = "flownex.domain";
    public static final String ORDER_IMPORT_QUEUE = "flownex.order.import";
    public static final String ORDER_EVENT_QUEUE = "flownex.event.order";
    public static final String INVENTORY_EVENT_QUEUE = "flownex.event.inventory";

    @Bean
    TopicExchange domainExchange() {
        return new TopicExchange(DOMAIN_EXCHANGE, true, false);
    }

    @Bean
    Queue orderImportQueue() {
        return new Queue(ORDER_IMPORT_QUEUE, true);
    }

    @Bean
    Queue orderEventQueue() {
        return new Queue(ORDER_EVENT_QUEUE, true);
    }

    @Bean
    Queue inventoryEventQueue() {
        return new Queue(INVENTORY_EVENT_QUEUE, true);
    }

    @Bean
    Binding orderImportBinding(TopicExchange domainExchange, Queue orderImportQueue) {
        return BindingBuilder.bind(orderImportQueue)
                .to(domainExchange)
                .with("order.import.requested");
    }

    @Bean
    Binding orderEventBinding(TopicExchange domainExchange, Queue orderEventQueue) {
        return BindingBuilder.bind(orderEventQueue)
                .to(domainExchange)
                .with("order.*");
    }

    @Bean
    Binding inventoryEventBinding(
            TopicExchange domainExchange,
            Queue inventoryEventQueue
    ) {
        return BindingBuilder.bind(inventoryEventQueue)
                .to(domainExchange)
                .with("inventory.*");
    }
}
