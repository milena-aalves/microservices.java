package br.edu.atitus.currency_service.configs;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuração do OpenAPI/Swagger para documentação da API
 */
@Configuration
public class OpenApiConfig {
    
    @Value("${server.port:8100}")
    private String serverPort;
    
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Currency Service API")
                        .description("API para conversão de moedas em tempo real utilizando dados do Banco Central do Brasil")
                        .version("v1.0.0")
                        .contact(new Contact()
                                .name("Equipe Backend")
                                .email("backend@atitus.edu.br")
                                .url("https://atitus.edu.br")
                        )
                        .license(new License()
                                .name("MIT License")
                                .url("https://opensource.org/licenses/MIT")
                        )
                )
                .servers(List.of(
                        new Server()
                                .url("http://localhost:" + serverPort)
                                .description("Servidor Local"),
                        new Server()
                                .url("https://api.currency.atitus.edu.br")
                                .description("Servidor de Produção")
                ));
    }
}
