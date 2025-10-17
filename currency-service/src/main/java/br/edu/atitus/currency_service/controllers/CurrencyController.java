package br.edu.atitus.currency_service.controllers;

import br.edu.atitus.currency_service.dtos.CurrencyConversionRequest;
import br.edu.atitus.currency_service.dtos.CurrencyConversionResponse;
import br.edu.atitus.currency_service.services.CurrencyConversionService;
import br.edu.atitus.currency_service.services.BusinessDayService;
import br.edu.atitus.currency_service.services.LocalCurrencyFallbackService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Controller para conversão de moedas
 * Integra com a API do Banco Central do Brasil para cotações em tempo real
 */
@RestController
@RequestMapping("/api/v1/currency")
@Tag(name = "Currency Conversion", description = "API para conversão de moedas em tempo real")
public class CurrencyController {
	
	private static final Logger log = LoggerFactory.getLogger(CurrencyController.class);
	
	private final CurrencyConversionService conversionService;
	private final BusinessDayService businessDayService;
	private final LocalCurrencyFallbackService fallbackService;
	private final CircuitBreakerRegistry circuitBreakerRegistry;
	private final CacheManager cacheManager;

	public CurrencyController(CurrencyConversionService conversionService, 
	                        BusinessDayService businessDayService,
	                        LocalCurrencyFallbackService fallbackService,
	                        CircuitBreakerRegistry circuitBreakerRegistry,
	                        CacheManager cacheManager) {
		this.conversionService = conversionService;
		this.businessDayService = businessDayService;
		this.fallbackService = fallbackService;
		this.circuitBreakerRegistry = circuitBreakerRegistry;
		this.cacheManager = cacheManager;
	}
	
	/**
	 * Converte um valor de uma moeda para outra
	 * Utiliza cotações em tempo real da API do Banco Central do Brasil
	 */
	@GetMapping("/convert/{value}/{source}/{target}")
	@Operation(
		summary = "Converte valor entre moedas",
		description = "Converte um valor de uma moeda para outra utilizando cotações em tempo real do BCB"
	)
	@ApiResponses(value = {
		@ApiResponse(responseCode = "200", description = "Conversão realizada com sucesso"),
		@ApiResponse(responseCode = "400", description = "Parâmetros inválidos ou moeda não suportada"),
		@ApiResponse(responseCode = "500", description = "Erro interno do servidor")
	})
	public ResponseEntity<CurrencyConversionResponse> convertCurrency(
			@Parameter(description = "Valor a ser convertido", example = "100.00")
			@PathVariable BigDecimal value,
			
			@Parameter(description = "Moeda de origem", example = "USD")
			@PathVariable String source,
			
			@Parameter(description = "Moeda de destino", example = "BRL")
			@PathVariable String target) {
		
		log.info("Recebida requisição de conversão: {} {} para {}", value, source, target);
		
		CurrencyConversionRequest request = new CurrencyConversionRequest(value, source, target);
		CurrencyConversionResponse response = conversionService.convertCurrency(request);
		
		log.info("Conversão realizada com sucesso: {} {} = {} {}", 
				value, source, response.convertedValue(), target);
		
		return ResponseEntity.ok(response);
	}
	
	/**
	 * Endpoint POST para conversão com validação completa
	 */
	@PostMapping("/convert")
	@Operation(
		summary = "Converte valor entre moedas (POST)",
		description = "Converte um valor de uma moeda para outra com validação completa dos parâmetros"
	)
	@ApiResponses(value = {
		@ApiResponse(responseCode = "200", description = "Conversão realizada com sucesso"),
		@ApiResponse(responseCode = "400", description = "Dados de entrada inválidos"),
		@ApiResponse(responseCode = "500", description = "Erro interno do servidor")
	})
	public ResponseEntity<CurrencyConversionResponse> convertCurrencyPost(
			@Valid @RequestBody CurrencyConversionRequest request) {
		
		log.info("Recebida requisição POST de conversão: {} {} para {}", 
				request.value(), request.sourceCurrency(), request.targetCurrency());
		
		CurrencyConversionResponse response = conversionService.convertCurrency(request);
		
		log.info("Conversão POST realizada com sucesso: {} {} = {} {}", 
				request.value(), request.sourceCurrency(), response.convertedValue(), request.targetCurrency());
		
		return ResponseEntity.ok(response);
	}
	
	/**
	 * Endpoint para testar o algoritmo de dias úteis
	 */
	@GetMapping("/business-day-info")
	@Operation(
		summary = "Informações sobre dias úteis",
		description = "Retorna informações sobre o último dia útil e algoritmo de cálculo"
	)
	@ApiResponses(value = {
		@ApiResponse(responseCode = "200", description = "Informações obtidas com sucesso"),
		@ApiResponse(responseCode = "500", description = "Erro interno do servidor")
	})
	public ResponseEntity<BusinessDayInfo> getBusinessDayInfo() {
		log.info("Solicitadas informações sobre dias úteis");
		
		LocalDate today = LocalDate.now();
		LocalDate lastBusinessDay = businessDayService.findLastBusinessDay(today);
		
		BusinessDayInfo info = new BusinessDayInfo(
			today,
			lastBusinessDay,
			businessDayService.isBusinessDay(today),
			businessDayService.getDateInfo(lastBusinessDay)
		);
		
		return ResponseEntity.ok(info);
	}
	
	/**
	 * Endpoint para monitorar o Circuit Breaker
	 */
	@GetMapping("/circuit-breaker-status")
	@Operation(
		summary = "Status do Circuit Breaker",
		description = "Retorna informações sobre o estado do Circuit Breaker da API do BCB"
	)
	@ApiResponses(value = {
		@ApiResponse(responseCode = "200", description = "Status obtido com sucesso"),
		@ApiResponse(responseCode = "500", description = "Erro interno do servidor")
	})
	public ResponseEntity<CircuitBreakerStatus> getCircuitBreakerStatus() {
		log.info("Solicitado status do Circuit Breaker");
		
		CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker("bcb-api");
		
		CircuitBreakerStatus status = new CircuitBreakerStatus(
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
	 * Endpoint para testar fallback
	 */
	@GetMapping("/test-fallback/{currency}")
	@Operation(
		summary = "Testar Fallback",
		description = "Testa o fallback para banco local de uma moeda específica"
	)
	@ApiResponses(value = {
		@ApiResponse(responseCode = "200", description = "Teste executado com sucesso"),
		@ApiResponse(responseCode = "404", description = "Fallback não disponível")
	})
	public ResponseEntity<FallbackTestResult> testFallback(
			@Parameter(description = "Código da moeda", example = "USD")
			@PathVariable String currency) {
		
		log.info("Testando fallback para moeda: {}", currency);
		
		String bcbCode = switch (currency.toUpperCase()) {
			case "USD" -> "1";
			case "EUR" -> "21619";
			case "GBP" -> "21620";
			case "ARS" -> "21621";
			case "CLP" -> "21622";
			case "COP" -> "21623";
			case "MXN" -> "21624";
			default -> null;
		};
		
		if (bcbCode == null) {
			return ResponseEntity.badRequest().build();
		}
		
		boolean hasFallback = fallbackService.hasLocalFallback(bcbCode);
		String fallbackInfo = fallbackService.getFallbackInfo(bcbCode);
		
		FallbackTestResult result = new FallbackTestResult(
			currency,
			bcbCode,
			hasFallback,
			fallbackInfo
		);
		
		return ResponseEntity.ok(result);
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
			getCacheStats("currency-rates"),
			getCacheStats("fallback-rates"),
			getCacheStats("business-days")
		);
		
		return ResponseEntity.ok(stats);
	}
	
	/**
	 * Endpoint para limpar cache específico
	 */
	@PostMapping("/cache/clear/{cacheName}")
	@Operation(
		summary = "Limpar Cache",
		description = "Limpa um cache específico (currency-rates, fallback-rates, business-days)"
	)
	@ApiResponses(value = {
		@ApiResponse(responseCode = "200", description = "Cache limpo com sucesso"),
		@ApiResponse(responseCode = "404", description = "Cache não encontrado")
	})
	public ResponseEntity<String> clearCache(
			@Parameter(description = "Nome do cache", example = "currency-rates")
			@PathVariable String cacheName) {
		
		log.info("Solicitada limpeza do cache: {}", cacheName);
		
		var cache = cacheManager.getCache(cacheName);
		if (cache != null) {
			cache.clear();
			log.info("Cache {} limpo com sucesso", cacheName);
			return ResponseEntity.ok("Cache " + cacheName + " limpo com sucesso");
		} else {
			log.warn("Cache {} não encontrado", cacheName);
			return ResponseEntity.notFound().build();
		}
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
	 * DTO para informações de dias úteis
	 */
	public record BusinessDayInfo(
		LocalDate today,
		LocalDate lastBusinessDay,
		boolean isTodayBusinessDay,
		String businessDayInfo
	) {}
	
	/**
	 * DTO para status do Circuit Breaker
	 */
	public record CircuitBreakerStatus(
		String state,
		int bufferedCalls,
		int successfulCalls,
		int failedCalls,
		float failureRate,
		float failureRateThreshold,
		long waitDurationInOpenStateSeconds
	) {}
	
	/**
	 * DTO para teste de fallback
	 */
	public record FallbackTestResult(
		String currency,
		String bcbCode,
		boolean hasFallback,
		String fallbackInfo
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
		CacheInfo currencyRates,
		CacheInfo fallbackRates,
		CacheInfo businessDays
	) {}
}
