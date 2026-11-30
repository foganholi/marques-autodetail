package br.com.marquesautodetail.api.servico;

import br.com.marquesautodetail.api.empresa.Empresa;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório Spring Data JPA de serviços. As consultas declaradas aqui são executadas sobre o
 * PostgreSQL; a autorização e as regras de negócio ficam no serviço.
 */
public interface ServicoRepository extends JpaRepository<Servico, Long> {
  List<Servico> findByEmpresaAndAtivoTrue(Empresa empresa);

  List<Servico> findByEmpresaIdAndAtivoTrue(Long empresaId);
}
