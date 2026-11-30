package br.com.marquesautodetail.api.avaliacao;

import br.com.marquesautodetail.api.avaliacao.dto.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/**
 * Recebe as requisições HTTP de avaliações, converte o JSON em DTOs e delega as regras ao serviço
 * correspondente.
 */
@RestController
public class AvaliacaoController {
  private final AvaliacaoService service;

  public AvaliacaoController(AvaliacaoService service) {
    this.service = service;
  }

  @PostMapping("/avaliacoes")
  public AvaliacaoResponse criar(@RequestBody AvaliacaoRequest r) {
    return service.criar(r);
  }

  @GetMapping("/empresas/{empresaId}/avaliacoes")
  public List<AvaliacaoResponse> porEmpresa(@PathVariable Long empresaId) {
    return service.porEmpresa(empresaId);
  }
}
