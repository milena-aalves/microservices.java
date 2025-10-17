package br.edu.atitus.currency_service.exceptions;

import br.edu.atitus.currency_service.clients.BCBClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Handler global para tratamento de exceções
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    
    @ExceptionHandler(BCBClient.UnsupportedCurrencyException.class)
    public ResponseEntity<ApiError> handleUnsupportedCurrency(BCBClient.UnsupportedCurrencyException ex) {
        log.warn("Moeda não suportada: {}", ex.getMessage());
        
        ApiError error = new ApiError(
            "UNSUPPORTED_CURRENCY",
            ex.getMessage(),
            LocalDateTime.now()
        );
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }
    
    @ExceptionHandler(BCBClient.CurrencyRateNotFoundException.class)
    public ResponseEntity<ApiError> handleCurrencyRateNotFound(BCBClient.CurrencyRateNotFoundException ex) {
        log.warn("Cotação não encontrada: {}", ex.getMessage());
        
        ApiError error = new ApiError(
            "CURRENCY_RATE_NOT_FOUND",
            ex.getMessage(),
            LocalDateTime.now()
        );
        
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }
    
    @ExceptionHandler(BCBClient.BCBApiException.class)
    public ResponseEntity<ApiError> handleBCBApiException(BCBClient.BCBApiException ex) {
        log.error("Erro na API do BCB: {}", ex.getMessage(), ex);
        
        ApiError error = new ApiError(
            "BCB_API_ERROR",
            "Erro temporário na consulta de cotações. Tente novamente em alguns minutos.",
            LocalDateTime.now()
        );
        
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(error);
    }
    
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Argumento inválido: {}", ex.getMessage());
        
        ApiError error = new ApiError(
            "INVALID_ARGUMENT",
            ex.getMessage(),
            LocalDateTime.now()
        );
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }
    
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidationException(MethodArgumentNotValidException ex) {
        log.warn("Erro de validação: {}", ex.getMessage());
        
        Map<String, String> validationErrors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error -> 
            validationErrors.put(error.getField(), error.getDefaultMessage())
        );
        
        ApiError error = new ApiError(
            "VALIDATION_ERROR",
            "Dados de entrada inválidos",
            LocalDateTime.now(),
            validationErrors
        );
        
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }
    
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGenericException(Exception ex) {
        log.error("Erro inesperado: {}", ex.getMessage(), ex);
        
        ApiError error = new ApiError(
            "INTERNAL_ERROR",
            "Erro interno do servidor. Tente novamente mais tarde.",
            LocalDateTime.now()
        );
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }
    
    /**
     * DTO para resposta de erro padronizada
     */
    public record ApiError(
        String code,
        String message,
        LocalDateTime timestamp,
        Map<String, String> details
    ) {
        public ApiError(String code, String message, LocalDateTime timestamp) {
            this(code, message, timestamp, null);
        }
    }
}
