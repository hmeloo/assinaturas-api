package br.com.assinaturas.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Value("${app.rabbitmq.exchange:subscription.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.renewal.queue:subscription.renewal.queue}")
    private String renewalQueue;

    @Value("${app.rabbitmq.renewal.routing-key:subscription.renewal}")
    private String renewalRoutingKey;

    @Bean
    public DirectExchange subscriptionExchange() {
        return new DirectExchange(exchange, true, false);
    }

    @Bean
    public Queue renewalQueue() {
        return QueueBuilder.durable(renewalQueue).build();
    }

    @Bean
    public Binding renewalBinding() {
        return BindingBuilder
            .bind(renewalQueue())
            .to(subscriptionExchange())
            .with(renewalRoutingKey);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }
}

