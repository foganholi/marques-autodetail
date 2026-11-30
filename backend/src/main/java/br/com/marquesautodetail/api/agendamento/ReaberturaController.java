package br.com.marquesautodetail.api.agendamento;

import br.com.marquesautodetail.api.agendamento.dto.AgendamentoResponse;
import org.springframework.web.bind.annotation.*;

/**
 * Recebe a nova confirmação explícita necessária para reabrir um agendamento cancelado; a
 * autorização continua no serviço.
 */
@RestController
public class ReaberturaController {
  private final AgendamentoService service;

  public ReaberturaController(AgendamentoService service) {
    this.service = service;
  }

  @PutMapping("/agendamentos/{id}/reabrir")
  public AgendamentoResponse reabrir(@PathVariable Long id) {
    return service.confirmar(id, true);
  }
}
