package br.com.marquesautodetail.api.avaliacao;

import br.com.marquesautodetail.api.empresa.Empresa;
import br.com.marquesautodetail.api.usuario.Usuario;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório Spring Data JPA de avaliações. As consultas declaradas aqui são executadas sobre o
 * PostgreSQL; a autorização e as regras de negócio ficam no serviço.
 */
public interface AvaliacaoRepository extends JpaRepository<Avaliacao, Long> {
  boolean existsByAgendamento(br.com.marquesautodetail.api.agendamento.Agendamento agendamento);

  List<Avaliacao> findByEmpresa(Empresa empresa);

  List<Avaliacao> findByCliente(Usuario cliente);
}
