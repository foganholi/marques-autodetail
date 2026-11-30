package br.com.marquesautodetail.api.empresa;

import br.com.marquesautodetail.api.usuario.Usuario;
import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

/**
 * Repositório Spring Data JPA de empresas. As consultas declaradas aqui são executadas sobre o
 * PostgreSQL; a autorização e as regras de negócio ficam no serviço.
 */
public interface EmpresaRepository extends JpaRepository<Empresa, Long> {
  Optional<Empresa> findByUsuario(Usuario usuario);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from Empresa e where e.id = :id")
  Optional<Empresa> bloquearParaAgendamento(@Param("id") Long id);
}
