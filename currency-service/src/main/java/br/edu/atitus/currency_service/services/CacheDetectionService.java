package br.edu.atitus.currency_service.services;

import br.edu.atitus.currency_service.enums.CurrencySource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * Serviço para detectar se uma resposta veio do cache
 */
@Service
public class CacheDetectionService {
    
    private static final Logger log = LoggerFactory.getLogger(CacheDetectionService.class);
    
    private final CacheManager cacheManager;
    
    public CacheDetectionService(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }
    
    /**
     * Verifica se uma cotação específica está no cache
     * 
     * @param currencyCode Código da moeda
     * @param date Data da cotação
     * @return true se estiver no cache, false caso contrário
     */
    public boolean isInCache(String currencyCode, LocalDate date) {
        try {
            Cache cache = cacheManager.getCache("currency-rates");
            if (cache != null) {
                String key = currencyCode + "_" + date;
                Cache.ValueWrapper wrapper = cache.get(key);
                boolean isCached = wrapper != null;
                
                if (isCached) {
                    log.debug("Cotação encontrada no cache: {} para {}", currencyCode, date);
                } else {
                    log.debug("Cotação não encontrada no cache: {} para {}", currencyCode, date);
                }
                
                return isCached;
            }
        } catch (Exception e) {
            log.warn("Erro ao verificar cache: {}", e.getMessage());
        }
        
        return false;
    }
    
    /**
     * Determina a origem real da cotação considerando o cache
     * 
     * @param originalSource Origem original (API_BCB ou LOCAL_DATABASE)
     * @param currencyCode Código da moeda
     * @param date Data da cotação
     * @return Origem real considerando o cache
     */
    public CurrencySource determineRealSource(CurrencySource originalSource, String currencyCode, LocalDate date) {
        if (isInCache(currencyCode, date)) {
            log.info("Cotação servida do cache: {} - Origem original: {}", currencyCode, originalSource);
            return CurrencySource.CACHE;
        }
        
        log.info("Cotação servida diretamente da origem: {} - {}", currencyCode, originalSource);
        return originalSource;
    }
    
    /**
     * Obtém estatísticas do cache para uma moeda específica
     * 
     * @param currencyCode Código da moeda
     * @param date Data da cotação
     * @return Informações sobre o cache
     */
    public CacheInfo getCacheInfo(String currencyCode, LocalDate date) {
        boolean isCached = isInCache(currencyCode, date);
        String key = currencyCode + "_" + date;
        
        return new CacheInfo(
            key,
            isCached,
            isCached ? "Presente no cache" : "Não encontrado no cache"
        );
    }
    
    /**
     * DTO para informações do cache
     */
    public record CacheInfo(
        String cacheKey,
        boolean isCached,
        String status
    ) {}
}
