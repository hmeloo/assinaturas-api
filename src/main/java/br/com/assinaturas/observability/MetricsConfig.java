package br.com.assinaturas.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MetricsConfig {

    @Bean
    public Counter renewSuccessCounter(MeterRegistry registry) {
        return Counter.builder("subscription.renew.success")
            .description("Número de renovações bem-sucedidas")
            .register(registry);
    }

    @Bean
    public Counter renewFailedCounter(MeterRegistry registry) {
        return Counter.builder("subscription.renew.failed")
            .description("Número de falhas na renovação")
            .register(registry);
    }

    @Bean
    public Counter subscriptionSuspendedCounter(MeterRegistry registry) {
        return Counter.builder("subscription.suspended")
            .description("Número de assinaturas suspensas")
            .register(registry);
    }

    @Bean
    public Counter subscriptionCreatedCounter(MeterRegistry registry) {
        return Counter.builder("subscription.created")
            .description("Número de assinaturas criadas")
            .register(registry);
    }

    @Bean
    public Counter subscriptionCanceledCounter(MeterRegistry registry) {
        return Counter.builder("subscription.canceled")
            .description("Número de assinaturas canceladas")
            .register(registry);
    }

    @Bean
    public Counter renewalProcessingErrorCounter(MeterRegistry registry) {
        return Counter.builder("subscription.renewal.processing.error")
            .description("Erros técnicos no processamento de renovação")
            .register(registry);
    }

    @Bean
    public Counter renewalBusinessErrorCounter(MeterRegistry registry) {
        return Counter.builder("subscription.renewal.business.error")
            .description("Erros de negócio no processamento de renovação")
            .register(registry);
    }
}

