package br.edu.atitus.currency_service.clients;

import br.edu.atitus.currency_service.dtos.BCBCurrencyResponse;
import br.edu.atitus.currency_service.dtos.CurrencyRateWithSource;
import br.edu.atitus.currency_service.enums.CurrencySource;
import br.edu.atitus.currency_service.services.BusinessDayService;
import br.edu.atitus.currency_service.services.LocalCurrencyFallbackService;
import br.edu.atitus.currency_service.services.CacheDetectionService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Cliente para integração com a API do Banco Central do Brasil
 * Busca cotações de moedas em tempo real usando Open Feign
 */
@Component
public class BCBClient {
    
    private static final Logger log = LoggerFactory.getLogger(BCBClient.class);
    
    // Códigos das moedas na API do BCB
    private static final String USD_CODE = "1";
    private static final String EUR_CODE = "21619";
    private static final String GBP_CODE = "21620";
    private static final String ARS_CODE = "21621";
    private static final String CLP_CODE = "21622";
    private static final String COP_CODE = "21623";
    private static final String MXN_CODE = "21624";
    
    private final BCBFeignClient feignClient;
    private final BusinessDayService businessDayService;
    private final LocalCurrencyFallbackService fallbackService;
    private final CircuitBreaker circuitBreaker;
    private final CacheDetectionService cacheDetectionService;
    
    public BCBClient(BCBFeignClient feignClient, 
                    BusinessDayService businessDayService,
                    LocalCurrencyFallbackService fallbackService,
                    CircuitBreaker circuitBreaker,
                    CacheDetectionService cacheDetectionService) {
        this.feignClient = feignClient;
        this.businessDayService = businessDayService;
        this.fallbackService = fallbackService;
        this.circuitBreaker = circuitBreaker;
        this.cacheDetectionService = cacheDetectionService;
    }
    
    /**
     * Busca cotação de uma moeda específica para o último dia útil
     * Utiliza cache Caffeine, Circuit Breaker e fallback para máxima resiliência
     * 
     * Regra de Cache: Após a primeira busca (BCB ou banco local), 
     * próximas requisições de mesma moeda são atendidas pelo cache
     */
    @Cacheable(value = "currency-rates", key = "#currencyCode + '_' + #date")
    public CurrencyRateWithSource getCurrencyRateWithSource(String currencyCode, LocalDate date) {
        log.info("Buscando cotação da moeda {} para a data {}", currencyCode, date);
        
        // Encontra o último dia útil
        LocalDate businessDay = businessDayService.findLastBusinessDay(date);
        log.info("Último dia útil encontrado: {} - {}", businessDay, businessDayService.getDateInfo(businessDay));
        
        try {
            // Executa com Circuit Breaker
            BCBCurrencyResponse currencyResponse = CircuitBreaker.decorateSupplier(circuitBreaker, () -> {
                try {
                    String formattedDate = businessDayService.formatDateForBCB(businessDay);
                    
                    BCBFeignClient.BCBApiResponse response = feignClient.getCotacaoMoedaDia(
                        currencyCode, 
                        formattedDate, 
                        "json"
                    );
                    
                    if (response != null && response.value() != null && !response.value().isEmpty()) {
                        BCBCurrencyResponse bcbResponse = response.value().get(0);
                        log.info("Cotação obtida com sucesso da API BCB: {} - Data: {} - Compra: {}, Venda: {}", 
                                currencyCode, businessDay, bcbResponse.cotacaoCompra(), bcbResponse.cotacaoVenda());
                        return bcbResponse;
                    } else {
                        log.warn("Nenhuma cotação encontrada na API BCB para moeda {} na data {}", currencyCode, businessDay);
                        throw new CurrencyRateNotFoundException("Cotação não encontrada para a moeda " + currencyCode);
                    }
                    
                } catch (Exception e) {
                    log.error("Erro na API do BCB: {}", e.getMessage(), e);
                    throw new BCBApiException("Erro na comunicação com a API do BCB: " + e.getMessage(), e);
                }
            }).get();
            
            // Determina a origem real considerando o cache
            CurrencySource realSource = cacheDetectionService.determineRealSource(
                CurrencySource.API_BCB, currencyCode, businessDay);
            
            return new CurrencyRateWithSource(currencyResponse, realSource);
            
        } catch (CallNotPermittedException e) {
            log.warn("Circuit Breaker aberto - Executando fallback para moeda {}", currencyCode);
            return executeFallback(currencyCode, businessDay);
            
        } catch (Exception e) {
            log.error("Erro geral ao buscar cotação: {}", e.getMessage(), e);
            return executeFallback(currencyCode, businessDay);
        }
    }
    
    /**
     * Executa fallback para banco local
     */
    private CurrencyRateWithSource executeFallback(String currencyCode, LocalDate date) {
        log.info("Executando fallback para moeda {} na data {}", currencyCode, date);
        
        BCBCurrencyResponse fallbackResponse = fallbackService.getLocalCurrencyRate(currencyCode, date);
        
        if (fallbackResponse != null) {
            log.info("Fallback executado com sucesso - Cotação local: {} = {}", 
                    currencyCode, fallbackResponse.cotacaoCompra());
            
            // Determina a origem real considerando o cache
            CurrencySource realSource = cacheDetectionService.determineRealSource(
                CurrencySource.LOCAL_DATABASE, currencyCode, date);
            
            return new CurrencyRateWithSource(fallbackResponse, realSource);
        } else {
            log.error("Fallback falhou - Nenhuma cotação disponível para moeda {}", currencyCode);
            throw new CurrencyRateNotFoundException("Nenhuma cotação disponível para a moeda " + currencyCode + 
                    " (API BCB indisponível e fallback local não encontrado)");
        }
    }
    
    /**
     * Busca cotação de uma moeda específica para o último dia útil
     * Método de compatibilidade que retorna apenas BCBCurrencyResponse
     * 
     * @deprecated Use getCurrencyRateWithSource() para obter informações de origem
     */
    @Deprecated
    public BCBCurrencyResponse getCurrencyRate(String currencyCode, LocalDate date) {
        CurrencyRateWithSource rateWithSource = getCurrencyRateWithSource(currencyCode, date);
        return rateWithSource.currencyRate();
    }
    
    /**
     * Busca cotação para o último dia útil disponível
     * Implementa fallback para encontrar dados disponíveis
     */
    @Cacheable(value = "currency-rates", key = "#currencyCode + '_last_business_day'")
    public BCBCurrencyResponse getCurrencyRateForLastBusinessDay(String currencyCode) {
        log.info("Buscando cotação da moeda {} para o último dia útil disponível", currencyCode);
        
        // Tenta buscar para os últimos 5 dias úteis
        for (int i = 0; i < 5; i++) {
            try {
                LocalDate businessDay = businessDayService.findLastBusinessDayWithData(i);
                BCBCurrencyResponse response = getCurrencyRate(currencyCode, businessDay);
                
                if (response != null) {
                    log.info("Cotação encontrada para moeda {} na data {}", currencyCode, businessDay);
                    return response;
                }
            } catch (Exception e) {
                log.warn("Tentativa {} falhou para moeda {}: {}", i + 1, currencyCode, e.getMessage());
            }
        }
        
        throw new CurrencyRateNotFoundException("Nenhuma cotação disponível para a moeda " + currencyCode);
    }
    
    /**
     * Obtém o código da moeda na API do BCB
     */
    public String getCurrencyCode(String currency) {
        return switch (currency.toUpperCase()) {
            case "USD" -> USD_CODE;
            case "EUR" -> EUR_CODE;
            case "GBP" -> GBP_CODE;
            case "ARS" -> ARS_CODE;
            case "CLP" -> CLP_CODE;
            case "COP" -> COP_CODE;
            case "MXN" -> MXN_CODE;
            default -> throw new UnsupportedCurrencyException("Moeda não suportada: " + currency);
        };
    }
    
    /**
     * Verifica se uma moeda é suportada
     */
    public boolean isCurrencySupported(String currency) {
        try {
            getCurrencyCode(currency);
            return true;
        } catch (UnsupportedCurrencyException e) {
            return false;
        }
    }
    
    
    /**
     * Exceção para moeda não suportada
     */
    public static class UnsupportedCurrencyException extends RuntimeException {
        public UnsupportedCurrencyException(String message) {
            super(message);
        }
    }
    
    /**
     * Exceção para cotação não encontrada
     */
    public static class CurrencyRateNotFoundException extends RuntimeException {
        public CurrencyRateNotFoundException(String message) {
            super(message);
        }
    }
    
    /**
     * Exceção para erro na API do BCB
     */
    public static class BCBApiException extends RuntimeException {
        public BCBApiException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
