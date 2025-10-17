package br.edu.atitus.product_service.controllers;

import br.edu.atitus.product_service.entities.ProductEntity;
import br.edu.atitus.product_service.services.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/**
 * Controller para operações de produtos com Circuit Breaker e Cache
 */
@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Product Management", description = "API para gerenciamento de produtos com conversão de moedas")
public class OpenProductController {
	
	private static final Logger log = LoggerFactory.getLogger(OpenProductController.class);
	
	private final ProductService productService;
	
	@Value("${server.port}")
	private int serverPort;

	public OpenProductController(ProductService productService) {
		this.productService = productService;
	}
	
	/**
	 * Busca produto por ID e converte preço para moeda de destino
	 * Utiliza Circuit Breaker e Cache para máxima resiliência
	 */
	@GetMapping("/{idProduct}/{targetCurrency}")
	@Operation(
		summary = "Buscar produto com conversão de moeda",
		description = "Busca um produto por ID e converte seu preço para a moeda de destino especificada"
	)
	@ApiResponses(value = {
		@ApiResponse(responseCode = "200", description = "Produto encontrado com sucesso"),
		@ApiResponse(responseCode = "404", description = "Produto não encontrado"),
		@ApiResponse(responseCode = "500", description = "Erro interno do servidor")
	})
	public ResponseEntity<ProductEntity> getProduct(
			@Parameter(description = "ID do produto", example = "1")
			@PathVariable Long idProduct,
			@Parameter(description = "Moeda de destino", example = "BRL")
			@PathVariable String targetCurrency) {
		
		log.info("Solicitado produto ID: {} com conversão para moeda: {}", idProduct, targetCurrency);
		
		// Busca produto com conversão usando cache otimizado
		Optional<ProductEntity> productOpt = productService.findProductWithConversion(idProduct, targetCurrency);
		
		if (productOpt.isEmpty()) {
			log.warn("Produto não encontrado: {}", idProduct);
			return ResponseEntity.notFound().build();
		}
		
		ProductEntity product = productOpt.get();
		
		// Adiciona informação do serviço
		product.setEnviroment("Product-service running on Port: " + serverPort + " - " + product.getEnviroment());
		
		log.info("Produto retornado: {} - Preço original: {} {} - Preço convertido: {} {} - Cache: {}", 
				product.getId(), product.getPrice(), product.getCurrency(), 
				product.getConvertedPrice(), targetCurrency, 
				product.getEnviroment().contains("Cache") ? "HIT" : "MISS");
		
		return ResponseEntity.ok(product);
	}
}
