package br.edu.atitus.product_service.clients;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class CurrencyClientFallback implements CurrencyClient {
    
    private static final Logger log = LoggerFactory.getLogger(CurrencyClientFallback.class);
    
    @Override
    public CurrencyResponse getCurrency(double value, String source, String target) {
        log.warn("Circuit Breaker Fallback executado - Currency-service indisponível. " +
                "Value: {}, Source: {}, Target: {}", value, source, target);
        
        CurrencyResponse fallbackResponse = new CurrencyResponse();
        fallbackResponse.setSource(source);
        fallbackResponse.setTarget(target);
        fallbackResponse.setConversionRate(0.0);
        fallbackResponse.setConvertedValue(-1.0);
        fallbackResponse.setEnviroment("Currency-service offline - Fallback executed");
        
        log.info("Fallback executado com sucesso - ConvertedValue: {}", fallbackResponse.getConvertedValue());
        
        return fallbackResponse;
    }
}
