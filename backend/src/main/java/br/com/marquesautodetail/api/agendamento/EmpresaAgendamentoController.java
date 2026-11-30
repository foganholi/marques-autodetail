package br.com.marquesautodetail.api.agendamento;

import br.com.marquesautodetail.api.agendamento.dto.AgendamentoResponse;
import java.util.*;
import org.springframework.web.bind.annotation.*;

/**
 * Expõe a consulta dos agendamentos de uma empresa. O serviço exige que o usuário autenticado seja
 * o proprietário.
 */
@RestController
public class EmpresaAgendamentoController {
  private final AgendamentoService service;

  public EmpresaAgendamentoController(AgendamentoService service) {
    this.service = service;
  }

  @GetMapping("/empresas/{empresaId}/agendamentos")
  public List<AgendamentoResponse> porEmpresa(@PathVariable Long empresaId) {
    return service.porEmpresa(empresaId);
  }
}
