package br.com.marquesautodetail.api.agendamento;

import br.com.marquesautodetail.api.empresa.Empresa;
import br.com.marquesautodetail.api.usuario.Usuario;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório Spring Data JPA de reservas. As consultas declaradas aqui são executadas sobre o
 * PostgreSQL; a autorização e as regras de negócio ficam no serviço.
 */
public interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {
  List<Agendamento> findByClienteOrderByDataDescHoraDesc(Usuario cliente);

  List<Agendamento> findByEmpresaOrderByDataDescHoraDesc(Empresa empresa);

  List<Agendamento> findByEmpresaAndDataAndStatusIn(
      Empresa empresa, LocalDate data, List<StatusAgendamento> status);
}
