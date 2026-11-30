package br.com.marquesautodetail.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.marquesautodetail.api.agendamento.AgendamentoRepository;
import br.com.marquesautodetail.api.empresa.*;
import br.com.marquesautodetail.api.horario.*;
import br.com.marquesautodetail.api.servico.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;

/**
 * Regressões dos limites de expediente: a geração de horários não pode circular pela meia-noite.
 */
class HorarioLimitesTest {
  EmpresaRepository empresas = mock(EmpresaRepository.class);
  ServicoRepository servicos = mock(ServicoRepository.class);
  HorarioRepository faixas = mock(HorarioRepository.class);
  AgendamentoRepository reservas = mock(AgendamentoRepository.class);
  HorarioService service = new HorarioService(faixas, empresas, servicos, reservas);
  Servico servico = new Servico();
  LocalDate data = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(1);

  @BeforeEach
  void preparar() {
    Empresa empresa = new Empresa();
    empresa.setId(1L);
    servico.setId(1L);
    servico.setEmpresa(empresa);
    servico.setAtivo(true);
    HorarioDisponivel faixa = new HorarioDisponivel();
    faixa.setHoraInicio(LocalTime.MIDNIGHT);
    faixa.setHoraFim(LocalTime.of(23, 59));
    when(empresas.findById(1L)).thenReturn(Optional.of(empresa));
    when(servicos.findById(1L)).thenReturn(Optional.of(servico));
    when(faixas.findByEmpresaIdAndDiaSemanaAndAtivoTrue(1L, data.getDayOfWeek()))
        .thenReturn(List.of(faixa));
    when(reservas.findByEmpresaAndDataAndStatusIn(eq(empresa), eq(data), anyList()))
        .thenReturn(List.of());
  }

  @Test
  @DisplayName("EX039 - Encerrar a geração em expediente que termina às 23:59")
  void EX039_expediente_ate_2359_tem_quantidade_finita() {
    servico.setDuracaoMinutos(60);
    List<String> horarios = service.listarHorariosDisponiveis(1L, 1L, data);
    assertEquals(46, horarios.size());
    assertEquals("00:00", horarios.get(0));
    assertEquals("22:30", horarios.get(horarios.size() - 1));
  }

  @Test
  @DisplayName("EX040 - Não oferecer um serviço cuja duração excede o expediente")
  void EX040_duracao_maior_que_um_dia_nao_reinicia_horarios() {
    servico.setDuracaoMinutos(Integer.MAX_VALUE);
    assertTrue(service.listarHorariosDisponiveis(1L, 1L, data).isEmpty());
  }
}
