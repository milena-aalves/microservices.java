package br.edu.atitus.currency_service.clients;

import br.edu.atitus.currency_service.dtos.BCBCurrencyResponse;
import br.edu.atitus.currency_service.services.LocalCurrencyFallbackService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

@Component
public class BCBFeignClientFallback implements BCBFeignClient {
    
    private static final Logger log = LoggerFactory.getLogger(BCBFeignClientFallback.class);
    private static final DateTimeFormatter BCB_DATE_FORMAT = DateTimeFormatter.ofPattern("MM-dd-yyyy");
    
    private final LocalCurrencyFallbackService fallbackService;
    
    public BCBFeignClientFallback(LocalCurrencyFallbackService fallbackService) {
        this.fallbackService = fallbackService;
    }
    
    @Override
    public BCBApiResponse getCotacaoMoedaDia(String moeda, String dataCotacao, String format) {
        log.warn("Circuit Breaker Fallback executado - API do BCB indisponível. Moeda: {}, Data: {}", 
                moeda, dataCotacao);
        
        try {
            LocalDate date = LocalDate.parse(dataCotacao, BCB_DATE_FORMAT);
            
            BCBCurrencyResponse fallbackResponse = fallbackService.getLocalCurrencyRate(moeda, date);
            
            if (fallbackResponse != null) {
                log.info("Fallback local executado com sucesso para moeda {} - Cotação: {}", 
                        moeda, fallbackResponse.cotacaoCompra());
                return new BCBApiResponse(List.of(fallbackResponse));
            } else {
                log.warn("Fallback local não disponível para moeda {}", moeda);
                return new BCBApiResponse(Collections.emptyList());
            }
            
        } catch (Exception e) {
            log.error("Erro no fallback para moeda {}: {}", moeda, e.getMessage(), e);
            return new BCBApiResponse(Collections.emptyList());
        }
    }
}
