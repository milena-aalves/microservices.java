package br.edu.atitus.currency_service.dtos;

import br.edu.atitus.currency_service.enums.CurrencySource;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO que encapsula uma cotação de moeda com sua origem
 */
public record CurrencyRateWithSource(
    BCBCurrencyResponse currencyRate,
    CurrencySource source,
    String sourceDescription
) {
    
    /**
     * Construtor conveniente que usa a descrição do enum
     */
    public CurrencyRateWithSource(BCBCurrencyResponse currencyRate, CurrencySource source) {
        this(currencyRate, source, source.getDescription());
    }
    
    /**
     * Construtor para casos onde precisamos de uma descrição customizada
     */
    public CurrencyRateWithSource(BCBCurrencyResponse currencyRate, CurrencySource source, String sourceDescription) {
        this.currencyRate = currencyRate;
        this.source = source;
        this.sourceDescription = sourceDescription;
    }
    
    /**
     * Obtém a cotação de compra
     */
    public BigDecimal getCotacaoCompra() {
        return currencyRate != null ? currencyRate.cotacaoCompra() : null;
    }
    
    /**
     * Obtém a cotação de venda
     */
    public BigDecimal getCotacaoVenda() {
        return currencyRate != null ? currencyRate.cotacaoVenda() : null;
    }
    
    /**
     * Obtém a data da cotação
     */
    public LocalDate getData() {
        return currencyRate != null ? currencyRate.data() : null;
    }
    
    /**
     * Obtém a data e hora da cotação
     */
    public String getDataHoraCotacao() {
        return currencyRate != null ? currencyRate.dataHoraCotacao() : null;
    }
}
