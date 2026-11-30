package br.com.marquesautodetail.api.horario;

import java.time.DayOfWeek;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório Spring Data JPA de expedientes. As consultas declaradas aqui são executadas sobre o
 * PostgreSQL; a autorização e as regras de negócio ficam no serviço.
 */
public interface HorarioRepository extends JpaRepository<HorarioDisponivel, Long> {
  List<HorarioDisponivel> findByEmpresaIdAndAtivoTrue(Long empresaId);

  List<HorarioDisponivel> findByEmpresaIdAndDiaSemanaAndAtivoTrue(
      Long empresaId, DayOfWeek diaSemana);
}
