package br.edu.atitus.currency_service.enums;

/**
 * Enum que representa a origem da cotação de moeda
 */
public enum CurrencySource {
    
    /**
     * Cotação obtida diretamente da API do Banco Central do Brasil
     */
    API_BCB("API BCB"),
    
    /**
     * Cotação obtida do banco de dados local (fallback)
     */
    LOCAL_DATABASE("Local Database"),
    
    /**
     * Cotação obtida do cache (Caffeine)
     */
    CACHE("Cache");
    
    private final String description;
    
    CurrencySource(String description) {
        this.description = description;
    }
    
    public String getDescription() {
        return description;
    }
    
    @Override
    public String toString() {
        return description;
    }
}
