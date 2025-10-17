package br.edu.atitus.currency_service.configs;

import br.edu.atitus.currency_service.clients.BCBFeignClientFallback;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.feign.FeignDecorators;
import io.github.resilience4j.feign.Resilience4jFeign;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Configuração do Resilience4j para Circuit Breaker
 */
@Configuration
public class ResilienceConfig {
    
    /**
     * Configuração do Circuit Breaker para API do BCB
     */
    @Bean
    public CircuitBreaker bcbCircuitBreaker() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .failureRateThreshold(50) // 50% de falhas para abrir o circuit
                .waitDurationInOpenState(Duration.ofSeconds(30)) // 30s em estado aberto
                .slidingWindowSize(10) // Últimas 10 chamadas
                .minimumNumberOfCalls(5) // Mínimo 5 chamadas para calcular taxa
                .permittedNumberOfCallsInHalfOpenState(3) // 3 chamadas em half-open
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .build();
        
        return CircuitBreaker.of("bcb-api", config);
    }
    
    /**
     * Configuração do Feign com Resilience4j
     */
    @Bean
    public feign.Feign.Builder feignBuilder(CircuitBreaker circuitBreaker, BCBFeignClientFallback fallback) {
        FeignDecorators decorators = FeignDecorators.builder()
                .withCircuitBreaker(circuitBreaker)
                .withFallback(fallback)
                .build();
        
        return Resilience4jFeign.builder(decorators);
    }
}
