package br.edu.atitus.currency_service.configs;

import feign.Logger;
import feign.Request;
import feign.Retryer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Configuração do Open Feign para chamadas HTTP
 */
@Configuration
public class FeignConfig {
    
    /**
     * Configuração de timeout para chamadas HTTP
     */
    @Bean
    public Request.Options requestOptions() {
        return new Request.Options(
            10, TimeUnit.SECONDS,  // connectTimeout
            30, TimeUnit.SECONDS,  // readTimeout
            true                   // followRedirects
        );
    }
    
    /**
     * Configuração de retry para chamadas falhadas
     */
    @Bean
    public Retryer retryer() {
        return new Retryer.Default(
            1000,                  // period
            3000,                  // maxPeriod
            3                      // maxAttempts
        );
    }
    
    /**
     * Configuração de logging para debug
     */
    @Bean
    public Logger.Level feignLoggerLevel() {
        return Logger.Level.BASIC;
    }
}
