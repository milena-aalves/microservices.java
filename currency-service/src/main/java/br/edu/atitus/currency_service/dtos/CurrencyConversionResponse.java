package br.edu.atitus.currency_service.dtos;

import br.edu.atitus.currency_service.enums.CurrencySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO para resposta de conversão de moedas
 */
public record CurrencyConversionResponse(
    BigDecimal originalValue,
    String sourceCurrency,
    String targetCurrency,
    BigDecimal conversionRate,
    BigDecimal convertedValue,
    LocalDateTime conversionDate,
    String environment
) {
    
    /**
     * Construtor conveniente que aceita CurrencySource
     */
    public CurrencyConversionResponse(BigDecimal originalValue, String sourceCurrency, 
                                   String targetCurrency, BigDecimal conversionRate, 
                                   BigDecimal convertedValue, LocalDateTime conversionDate, 
                                   CurrencySource source) {
        this(originalValue, sourceCurrency, targetCurrency, conversionRate, 
             convertedValue, conversionDate, source.getDescription());
    }
}
