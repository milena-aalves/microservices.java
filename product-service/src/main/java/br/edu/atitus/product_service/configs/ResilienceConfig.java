package br.edu.atitus.product_service.configs;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Configuração do Resilience4j para Circuit Breaker
 */
@Configuration
public class ResilienceConfig {

    public static final String CURRENCY_SERVICE_CIRCUIT_BREAKER = "currency-service";

    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        CircuitBreakerConfig circuitBreakerConfig = CircuitBreakerConfig.custom()
            .failureRateThreshold(50) // 50% de falhas para abrir o circuito
            .waitDurationInOpenState(Duration.ofSeconds(30)) // 30s em estado aberto
            .slidingWindowSize(10) // Últimas 10 chamadas
            .minimumNumberOfCalls(5) // Mínimo 5 chamadas para calcular taxa
            .permittedNumberOfCallsInHalfOpenState(3) // 3 chamadas em half-open
            .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
            .build();

        return CircuitBreakerRegistry.of(circuitBreakerConfig);
    }

    @Bean(name = CURRENCY_SERVICE_CIRCUIT_BREAKER)
    public CircuitBreaker currencyServiceCircuitBreaker(CircuitBreakerRegistry circuitBreakerRegistry) {
        return circuitBreakerRegistry.circuitBreaker(CURRENCY_SERVICE_CIRCUIT_BREAKER);
    }
}
