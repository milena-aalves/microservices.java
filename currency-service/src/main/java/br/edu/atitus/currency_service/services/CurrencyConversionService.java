package br.edu.atitus.currency_service.services;

import br.edu.atitus.currency_service.clients.BCBClient;
import br.edu.atitus.currency_service.dtos.BCBCurrencyResponse;
import br.edu.atitus.currency_service.dtos.CurrencyConversionRequest;
import br.edu.atitus.currency_service.dtos.CurrencyConversionResponse;
import br.edu.atitus.currency_service.dtos.CurrencyRateWithSource;
import br.edu.atitus.currency_service.enums.CurrencySource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Serviço responsável pela conversão de moedas
 * Integra com a API do Banco Central do Brasil para obter cotações em tempo real
 */
@Service
public class CurrencyConversionService {
    
    private static final Logger log = LoggerFactory.getLogger(CurrencyConversionService.class);
    
    private final BCBClient bcbClient;
    private final int serverPort;
    
    public CurrencyConversionService(BCBClient bcbClient, 
                                   @Value("${server.port:8100}") int serverPort) {
        this.bcbClient = bcbClient;
        this.serverPort = serverPort;
    }
    
    /**
     * Converte um valor de uma moeda para outra
     * Utiliza cotações em tempo real da API do BCB
     */
    public CurrencyConversionResponse convertCurrency(CurrencyConversionRequest request) {
        log.info("Iniciando conversão: {} {} para {}", 
                request.value(), request.sourceCurrency(), request.targetCurrency());
        
        // Validações básicas
        validateCurrencySupport(request.sourceCurrency());
        validateCurrencySupport(request.targetCurrency());
        
        // Caso especial: conversão para a mesma moeda
        if (request.sourceCurrency().equalsIgnoreCase(request.targetCurrency())) {
            return createSameCurrencyResponse(request);
        }
        
        // Caso especial: conversão de/para BRL (Real Brasileiro)
        if (isBRLConversion(request.sourceCurrency(), request.targetCurrency())) {
            return handleBRLConversion(request);
        }
        
        // Conversão entre moedas estrangeiras (via USD como intermediária)
        return handleForeignCurrencyConversion(request);
    }
    
    /**
     * Valida se a moeda é suportada
     */
    private void validateCurrencySupport(String currency) {
        if (!bcbClient.isCurrencySupported(currency) && !"BRL".equalsIgnoreCase(currency)) {
            throw new IllegalArgumentException("Moeda não suportada: " + currency);
        }
    }
    
    /**
     * Cria resposta para conversão da mesma moeda
     */
    private CurrencyConversionResponse createSameCurrencyResponse(CurrencyConversionRequest request) {
        log.info("Conversão da mesma moeda detectada: {}", request.sourceCurrency());
        
        return new CurrencyConversionResponse(
                request.value(),
                request.sourceCurrency().toUpperCase(),
                request.targetCurrency().toUpperCase(),
                BigDecimal.ONE,
                request.value(),
                LocalDateTime.now(),
                "Currency service running on port: " + serverPort
        );
    }
    
    /**
     * Verifica se é uma conversão envolvendo BRL
     */
    private boolean isBRLConversion(String source, String target) {
        return "BRL".equalsIgnoreCase(source) || "BRL".equalsIgnoreCase(target);
    }
    
    /**
     * Processa conversão envolvendo BRL
     */
    private CurrencyConversionResponse handleBRLConversion(CurrencyConversionRequest request) {
        String foreignCurrency = "BRL".equalsIgnoreCase(request.sourceCurrency()) 
                ? request.targetCurrency() 
                : request.sourceCurrency();
        
        log.info("Processando conversão BRL: {} -> {}", request.sourceCurrency(), request.targetCurrency());
        
        CurrencyRateWithSource rateWithSource = bcbClient.getCurrencyRateWithSource(
                bcbClient.getCurrencyCode(foreignCurrency), 
                LocalDate.now()
        );
        
        BigDecimal conversionRate = calculateBRLConversionRate(
                request.sourceCurrency(), 
                request.targetCurrency(), 
                rateWithSource.currencyRate()
        );
        
        BigDecimal convertedValue = request.value().multiply(conversionRate)
                .setScale(2, RoundingMode.HALF_UP);
        
        return new CurrencyConversionResponse(
                request.value(),
                request.sourceCurrency().toUpperCase(),
                request.targetCurrency().toUpperCase(),
                conversionRate,
                convertedValue,
                LocalDateTime.now(),
                rateWithSource.source()
        );
    }
    
    /**
     * Calcula taxa de conversão para BRL
     */
    private BigDecimal calculateBRLConversionRate(String source, String target, BCBCurrencyResponse bcbResponse) {
        if ("BRL".equalsIgnoreCase(source)) {
            // BRL para moeda estrangeira: usar cotação de venda
            return BigDecimal.ONE.divide(bcbResponse.cotacaoVenda(), 6, RoundingMode.HALF_UP);
        } else {
            // Moeda estrangeira para BRL: usar cotação de compra
            return bcbResponse.cotacaoCompra();
        }
    }
    
    /**
     * Processa conversão entre moedas estrangeiras (via USD)
     */
    private CurrencyConversionResponse handleForeignCurrencyConversion(CurrencyConversionRequest request) {
        log.info("Processando conversão entre moedas estrangeiras: {} -> {}", 
                request.sourceCurrency(), request.targetCurrency());
        
        // Converter de moeda origem para USD
        BigDecimal usdValue = convertToUSD(request.value(), request.sourceCurrency());
        
        // Converter de USD para moeda destino
        BigDecimal finalValue = convertFromUSD(usdValue, request.targetCurrency());
        
        // Calcular taxa de conversão final
        BigDecimal conversionRate = finalValue.divide(request.value(), 6, RoundingMode.HALF_UP);
        
        return new CurrencyConversionResponse(
                request.value(),
                request.sourceCurrency().toUpperCase(),
                request.targetCurrency().toUpperCase(),
                conversionRate,
                finalValue,
                LocalDateTime.now(),
                "Currency service running on port: " + serverPort
        );
    }
    
    /**
     * Converte valor para USD
     */
    private BigDecimal convertToUSD(BigDecimal value, String sourceCurrency) {
        if ("USD".equalsIgnoreCase(sourceCurrency)) {
            return value;
        }
        
        CurrencyRateWithSource rateWithSource = bcbClient.getCurrencyRateWithSource(
                bcbClient.getCurrencyCode(sourceCurrency), 
                LocalDate.now()
        );
        
        // Para converter para USD, dividir pela cotação de compra
        return value.divide(rateWithSource.currencyRate().cotacaoCompra(), 6, RoundingMode.HALF_UP);
    }
    
    /**
     * Converte valor de USD para moeda destino
     */
    private BigDecimal convertFromUSD(BigDecimal usdValue, String targetCurrency) {
        if ("USD".equalsIgnoreCase(targetCurrency)) {
            return usdValue;
        }
        
        CurrencyRateWithSource rateWithSource = bcbClient.getCurrencyRateWithSource(
                bcbClient.getCurrencyCode(targetCurrency), 
                LocalDate.now()
        );
        
        // Para converter de USD, multiplicar pela cotação de compra
        return usdValue.multiply(rateWithSource.currencyRate().cotacaoCompra());
    }
}
