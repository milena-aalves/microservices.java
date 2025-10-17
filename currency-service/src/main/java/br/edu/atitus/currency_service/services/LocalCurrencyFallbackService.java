package br.edu.atitus.currency_service.services;

import br.edu.atitus.currency_service.dtos.BCBCurrencyResponse;
import br.edu.atitus.currency_service.entities.CurrencyEntity;
import br.edu.atitus.currency_service.repositories.CurrencyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Serviço de Fallback para buscar cotações no banco de dados local
 * Executado quando a API do BCB está indisponível
 */
@Service
public class LocalCurrencyFallbackService {
    
    private static final Logger log = LoggerFactory.getLogger(LocalCurrencyFallbackService.class);
    private static final DateTimeFormatter BCB_DATE_FORMAT = DateTimeFormatter.ofPattern("MM-dd-yyyy");
    
    private final CurrencyRepository currencyRepository;
    
    public LocalCurrencyFallbackService(CurrencyRepository currencyRepository) {
        this.currencyRepository = currencyRepository;
    }
    
    /**
     * Busca cotação no banco local como fallback
     * Utiliza cache para otimizar consultas repetidas
     * 
     * @param currencyCode Código da moeda no BCB
     * @param date Data solicitada
     * @return Cotação do banco local ou null se não encontrada
     */
    @Cacheable(value = "fallback-rates", key = "#currencyCode + '_fallback_' + #date")
    public BCBCurrencyResponse getLocalCurrencyRate(String currencyCode, LocalDate date) {
        log.info("Executando fallback - Buscando cotação local para moeda {} na data {}", currencyCode, date);
        
        try {
            // Converte código BCB para moeda
            String currency = convertBcbCodeToCurrency(currencyCode);
            if (currency == null) {
                log.warn("Moeda não suportada no fallback: {}", currencyCode);
                return null;
            }
            
            // Busca no banco local (simulando conversão para BRL)
            CurrencyEntity entity = currencyRepository.findBySourceAndTarget(currency, "BRL")
                    .orElse(null);
            
            if (entity == null) {
                log.warn("Cotação não encontrada no banco local para moeda {}", currency);
                return null;
            }
            
            // Cria resposta no formato BCB
            BCBCurrencyResponse response = new BCBCurrencyResponse(
                    date,
                    BigDecimal.valueOf(entity.getConversionRate()),
                    BigDecimal.valueOf(entity.getConversionRate()),
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))
            );
            
            log.info("Fallback executado com sucesso - Cotação local encontrada: {} = {}", 
                    currency, entity.getConversionRate());
            
            return response;
            
        } catch (Exception e) {
            log.error("Erro no fallback para moeda {}: {}", currencyCode, e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * Converte código BCB para código de moeda
     */
    private String convertBcbCodeToCurrency(String bcbCode) {
        return switch (bcbCode) {
            case "1" -> "USD";
            case "21619" -> "EUR";
            case "21620" -> "GBP";
            case "21621" -> "ARS";
            case "21622" -> "CLP";
            case "21623" -> "COP";
            case "21624" -> "MXN";
            default -> null;
        };
    }
    
    /**
     * Verifica se uma moeda tem fallback disponível
     */
    public boolean hasLocalFallback(String currencyCode) {
        String currency = convertBcbCodeToCurrency(currencyCode);
        if (currency == null) {
            return false;
        }
        
        return currencyRepository.findBySourceAndTarget(currency, "BRL").isPresent();
    }
    
    /**
     * Obtém informações sobre o fallback disponível
     */
    public String getFallbackInfo(String currencyCode) {
        String currency = convertBcbCodeToCurrency(currencyCode);
        if (currency == null) {
            return "Moeda não suportada no fallback";
        }
        
        return currencyRepository.findBySourceAndTarget(currency, "BRL")
                .map(entity -> String.format("Fallback disponível: %s -> BRL = %.2f", 
                        currency, entity.getConversionRate()))
                .orElse("Fallback não disponível para esta moeda");
    }
}
