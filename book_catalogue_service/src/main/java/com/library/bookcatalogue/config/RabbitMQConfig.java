package com.library.bookcatalogue.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Queue for receiving availability update events from Reservation Service
    public static final String BOOK_AVAILABILITY_QUEUE = "book-availability-queue";
    public static final String AVAILABILITY_EXCHANGE = "availability-exchange";
    public static final String AVAILABILITY_ROUTING_KEY = "book.availability.update";

    @Bean
    public Queue bookAvailabilityQueue() {
        return new Queue(BOOK_AVAILABILITY_QUEUE, true);
    }

    @Bean
    public DirectExchange availabilityExchange() {
        return new DirectExchange(AVAILABILITY_EXCHANGE, true, false);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public Binding bookAvailabilityBinding(Queue bookAvailabilityQueue, DirectExchange availabilityExchange) {
        return BindingBuilder.bind(bookAvailabilityQueue)
                .to(availabilityExchange)
                .with(AVAILABILITY_ROUTING_KEY);
    }
}