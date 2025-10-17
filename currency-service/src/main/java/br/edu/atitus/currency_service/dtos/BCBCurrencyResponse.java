package br.edu.atitus.currency_service.dtos;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO para resposta da API do Banco Central do Brasil
 * Representa uma cotação de moeda específica
 */
public record BCBCurrencyResponse(
    @JsonProperty("data") LocalDate data,
    @JsonProperty("cotacaoCompra") BigDecimal cotacaoCompra,
    @JsonProperty("cotacaoVenda") BigDecimal cotacaoVenda,
    @JsonProperty("dataHoraCotacao") String dataHoraCotacao
) {}
