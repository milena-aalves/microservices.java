package br.edu.atitus.currency_service.clients;

import br.edu.atitus.currency_service.dtos.BCBCurrencyResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(
    name = "bcb-api",
    url = "${app.bcb.api.url:https://olinda.bcb.gov.br/olinda/servico/PTAX/versao/v1/odata}",
    fallback = BCBFeignClientFallback.class
)
public interface BCBFeignClient {
    
    @GetMapping("/CotacaoMoedaDia(moeda=@moeda,dataCotacao=@dataCotacao)")
    BCBApiResponse getCotacaoMoedaDia(
        @RequestParam("@moeda") String moeda,
        @RequestParam("@dataCotacao") String dataCotacao,
        @RequestParam("$format") String format
    );
    
    record BCBApiResponse(List<BCBCurrencyResponse> value) {}
}
