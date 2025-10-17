package br.edu.atitus.product_service.services;

import br.edu.atitus.product_service.clients.CurrencyClient;
import br.edu.atitus.product_service.clients.CurrencyResponse;
import br.edu.atitus.product_service.entities.ProductEntity;
import br.edu.atitus.product_service.repositories.ProductRepository;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class ProductService {
    
    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    
    private final ProductRepository productRepository;
    private final CurrencyClient currencyClient;
    private final CircuitBreaker circuitBreaker;
    
    public ProductService(ProductRepository productRepository, 
                         CurrencyClient currencyClient,
                         CircuitBreaker circuitBreaker) {
        this.productRepository = productRepository;
        this.currencyClient = currencyClient;
        this.circuitBreaker = circuitBreaker;
    }
    
    @Cacheable(value = "products", key = "#id")
    public Optional<ProductEntity> findById(Long id) {
        log.info("Buscando produto com ID: {}", id);
        return productRepository.findById(id);
    }
    
    @Cacheable(value = "product-conversions", key = "#product.id + '_' + #targetCurrency")
    public ProductEntity convertProductPrice(ProductEntity product, String targetCurrency) {
        log.info("Convertendo preço do produto {} de {} para {} (Cache miss)", 
                product.getId(), product.getCurrency(), targetCurrency);
        
        if (targetCurrency.equalsIgnoreCase(product.getCurrency())) {
            product.setConvertedPrice(product.getPrice());
            product.setEnviroment("Product-service - Same currency");
            return product;
        }
        
        try {
            CurrencyResponse currencyResponse = CircuitBreaker.decorateSupplier(circuitBreaker, () -> {
                log.info("Chamando currency-service para conversão: {} {} -> {}", 
                        product.getPrice(), product.getCurrency(), targetCurrency);
                return currencyClient.getCurrency(product.getPrice(), product.getCurrency(), targetCurrency);
            }).get();
            
            product.setConvertedPrice(currencyResponse.getConvertedValue());
            product.setEnviroment("Product-service - " + currencyResponse.getEnviroment());
            
            log.info("Conversão realizada com sucesso: {} -> {} (Rate: {})", 
                    product.getPrice(), currencyResponse.getConvertedValue(), 
                    currencyResponse.getConversionRate());
            
        } catch (CallNotPermittedException e) {
            log.warn("Circuit Breaker aberto - Executando fallback para produto {}", product.getId());
            executeFallback(product, targetCurrency);
            
        } catch (Exception e) {
            log.error("Erro na conversão de moeda: {}", e.getMessage(), e);
            executeFallback(product, targetCurrency);
        }
        
        return product;
    }
    
    private void executeFallback(ProductEntity product, String targetCurrency) {
        log.warn("Executando fallback para produto {} - Currency-service indisponível", product.getId());
        
        product.setConvertedPrice(-1.0);
        product.setEnviroment("Product-service - Currency-service offline (Fallback: -1)");
        
        log.info("Fallback executado - ConvertedPrice definido como -1 para produto {}", product.getId());
    }
    
    @Cacheable(value = "product-conversions", key = "#productId + '_' + #targetCurrency")
    public Optional<ProductEntity> findProductWithConversion(Long productId, String targetCurrency) {
        log.info("Buscando produto {} com conversão para {} (Cache miss)", productId, targetCurrency);
        
        Optional<ProductEntity> productOpt = productRepository.findById(productId);
        
        if (productOpt.isEmpty()) {
            log.warn("Produto não encontrado: {}", productId);
            return Optional.empty();
        }
        
        ProductEntity product = productOpt.get();
        
        if (targetCurrency.equalsIgnoreCase(product.getCurrency())) {
            product.setConvertedPrice(product.getPrice());
            product.setEnviroment("Product-service - Same currency");
            return Optional.of(product);
        }
        
        try {
            CurrencyResponse currencyResponse = CircuitBreaker.decorateSupplier(circuitBreaker, () -> {
                log.info("Chamando currency-service para conversão: {} {} -> {}", 
                        product.getPrice(), product.getCurrency(), targetCurrency);
                return currencyClient.getCurrency(product.getPrice(), product.getCurrency(), targetCurrency);
            }).get();
            
            product.setConvertedPrice(currencyResponse.getConvertedValue());
            product.setEnviroment("Product-service - " + currencyResponse.getEnviroment());
            
            log.info("Conversão realizada com sucesso: {} -> {} (Rate: {})", 
                    product.getPrice(), currencyResponse.getConvertedValue(), 
                    currencyResponse.getConversionRate());
            
        } catch (CallNotPermittedException e) {
            log.warn("Circuit Breaker aberto - Executando fallback para produto {}", product.getId());
            executeFallback(product, targetCurrency);
            
        } catch (Exception e) {
            log.error("Erro na conversão de moeda: {}", e.getMessage(), e);
            executeFallback(product, targetCurrency);
        }
        
        return Optional.of(product);
    }
}
