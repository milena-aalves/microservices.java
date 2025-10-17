package br.edu.atitus.product_service.controllers;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller para monitoramento do Circuit Breaker e Cache
 */
@RestController
@RequestMapping("/api/v1/monitoring")
@Tag(name = "Monitoring", description = "Endpoints para monitoramento do sistema")
public class MonitoringController {
    
    private static final Logger log = LoggerFactory.getLogger(MonitoringController.class);
    
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final CacheManager cacheManager;
    
    public MonitoringController(CircuitBreakerRegistry circuitBreakerRegistry, CacheManager cacheManager) {
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.cacheManager = cacheManager;
    }
    
    /**
     * Endpoint para monitorar o status do Circuit Breaker
     */
    @GetMapping("/circuit-breaker-status")
    @Operation(
        summary = "Status do Circuit Breaker",
        description = "Retorna o estado atual do Circuit Breaker para o currency-service"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Status obtido com sucesso"),
        @ApiResponse(responseCode = "500", description = "Erro interno do servidor")
    })
    public ResponseEntity<CircuitBreakerStatus> getCircuitBreakerStatus() {
        log.info("Solicitado status do Circuit Breaker");
        
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker("currency-service");
        
        CircuitBreakerStatus status = new CircuitBreakerStatus(
            circuitBreaker.getName(),
            circuitBreaker.getState().name(),
            circuitBreaker.getMetrics().getNumberOfBufferedCalls(),
            circuitBreaker.getMetrics().getNumberOfSuccessfulCalls(),
            circuitBreaker.getMetrics().getNumberOfFailedCalls(),
            circuitBreaker.getMetrics().getFailureRate(),
            circuitBreaker.getCircuitBreakerConfig().getFailureRateThreshold(),
            30L // Valor fixo para waitDurationInOpenState
        );
        
        return ResponseEntity.ok(status);
    }
    
    /**
     * Endpoint para monitorar estatísticas do cache
     */
    @GetMapping("/cache-stats")
    @Operation(
        summary = "Estatísticas do Cache",
        description = "Retorna estatísticas detalhadas dos caches Caffeine"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Estatísticas obtidas com sucesso"),
        @ApiResponse(responseCode = "500", description = "Erro interno do servidor")
    })
    public ResponseEntity<CacheStatsResponse> getCacheStats() {
        log.info("Solicitadas estatísticas do cache");
        
        CacheStatsResponse stats = new CacheStatsResponse(
            getCacheStats("products"),
            getCacheStats("product-conversions"),
            getCacheStats("currency-conversions")
        );
        
        return ResponseEntity.ok(stats);
    }
    
    /**
     * Endpoint para limpar todos os caches
     */
    @PostMapping("/cache/clear-all")
    @Operation(
        summary = "Limpar Todos os Caches",
        description = "Limpa todos os caches do sistema"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Todos os caches foram limpos")
    })
    public ResponseEntity<String> clearAllCaches() {
        log.info("Solicitada limpeza de todos os caches");
        
        cacheManager.getCacheNames().forEach(cacheName -> {
            var cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.clear();
                log.info("Cache {} limpo", cacheName);
            }
        });
        
        return ResponseEntity.ok("Todos os caches foram limpos com sucesso");
    }
    
    /**
     * Obtém estatísticas de um cache específico
     */
    private CacheInfo getCacheStats(String cacheName) {
        var cache = cacheManager.getCache(cacheName);
        if (cache instanceof CaffeineCache caffeineCache) {
            var stats = caffeineCache.getNativeCache().stats();
            return new CacheInfo(
                cacheName,
                stats.requestCount(),
                stats.hitCount(),
                stats.missCount(),
                stats.hitRate(),
                stats.evictionCount(),
                caffeineCache.getNativeCache().estimatedSize()
            );
        }
        return new CacheInfo(cacheName, 0, 0, 0, 0.0, 0, 0);
    }
    
    /**
     * DTO para status do Circuit Breaker
     */
    public record CircuitBreakerStatus(
        String name,
        String state,
        int bufferedCalls,
        long successfulCalls,
        long failedCalls,
        float failureRate,
        float failureRateThreshold,
        long waitDurationInOpenStateSeconds
    ) {}
    
    /**
     * DTO para estatísticas de cache
     */
    public record CacheInfo(
        String cacheName,
        long requestCount,
        long hitCount,
        long missCount,
        double hitRate,
        long evictionCount,
        long estimatedSize
    ) {}
    
    /**
     * DTO para resposta de estatísticas de cache
     */
    public record CacheStatsResponse(
        CacheInfo products,
        CacheInfo productConversions,
        CacheInfo currencyConversions
    ) {}
}
