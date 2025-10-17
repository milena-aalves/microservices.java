package br.edu.atitus.currency_service.dtos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * DTO para requisição de conversão de moedas
 */
public record CurrencyConversionRequest(
    @NotNull(message = "Valor é obrigatório")
    @DecimalMin(value = "0.01", message = "Valor deve ser maior que zero")
    BigDecimal value,
    
    @NotBlank(message = "Moeda origem é obrigatória")
    String sourceCurrency,
    
    @NotBlank(message = "Moeda destino é obrigatória")
    String targetCurrency
) {}
