package br.com.marquesautodetail.api.horario;

import br.com.marquesautodetail.api.agendamento.Agendamento;
import br.com.marquesautodetail.api.agendamento.AgendamentoRepository;
import br.com.marquesautodetail.api.agendamento.StatusAgendamento;
import br.com.marquesautodetail.api.empresa.Empresa;
import br.com.marquesautodetail.api.empresa.EmpresaRepository;
import br.com.marquesautodetail.api.horario.dto.HorarioRequest;
import br.com.marquesautodetail.api.horario.dto.HorarioResponse;
import br.com.marquesautodetail.api.servico.Servico;
import br.com.marquesautodetail.api.servico.ServicoRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gera opções de início a cada 30 minutos dentro do expediente. Desconta reservas pendentes ou
 * confirmadas e rejeita serviços inativos, de outra empresa ou com duração inválida.
 */
@Service
public class HorarioService {

  private static final int INTERVALO_MINUTOS = 30;

  private final HorarioRepository repo;
  private final EmpresaRepository empresas;
  private final ServicoRepository servicos;
  private final AgendamentoRepository agendamentos;

  public HorarioService(
      HorarioRepository repo,
      EmpresaRepository empresas,
      ServicoRepository servicos,
      AgendamentoRepository agendamentos) {
    this.repo = repo;
    this.empresas = empresas;
    this.servicos = servicos;
    this.agendamentos = agendamentos;
  }

  public List<HorarioResponse> listar(Long empresaId) {
    return repo.findByEmpresaIdAndAtivoTrue(empresaId).stream()
        .sorted(
            Comparator.comparing(HorarioDisponivel::getDiaSemana)
                .thenComparing(HorarioDisponivel::getHoraInicio))
        .map(this::toResponse)
        .toList();
  }

  public List<String> listarHorariosDisponiveis(Long empresaId, Long servicoId, LocalDate data) {
    if (data == null || data.isBefore(LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo"))))
      return List.of();
    Empresa empresa =
        empresas
            .findById(empresaId)
            .orElseThrow(() -> new IllegalArgumentException("Empresa não encontrada"));

    Servico servico =
        servicos
            .findById(servicoId)
            .orElseThrow(() -> new IllegalArgumentException("Serviço não encontrado"));

    if (!Boolean.TRUE.equals(servico.getAtivo())
        || servico.getEmpresa() == null
        || !java.util.Objects.equals(servico.getEmpresa().getId(), empresa.getId())) {
      return List.of();
    }

    var horariosDoDia =
        repo.findByEmpresaIdAndDiaSemanaAndAtivoTrue(empresaId, data.getDayOfWeek());
    if (horariosDoDia.isEmpty()) return List.of();

    var agendamentosDoDia =
        agendamentos.findByEmpresaAndDataAndStatusIn(
            empresa, data, List.of(StatusAgendamento.PENDENTE, StatusAgendamento.CONFIRMADO));

    List<String> disponiveis = new ArrayList<>();
    int duracao = servico.getDuracaoMinutos() == null ? 60 : servico.getDuracaoMinutos();
    if (duracao <= 0) throw new IllegalArgumentException("Duração deve ser positiva");

    for (HorarioDisponivel faixa : horariosDoDia) {
      // Minutos inteiros não voltam a zero ao atravessar a meia-noite, como LocalTime.
      // A subtração também evita estouro ao receber uma duração muito grande.
      int primeiroMinuto = faixa.getHoraInicio().toSecondOfDay() / 60;
      int ultimoMinuto = faixa.getHoraFim().toSecondOfDay() / 60;
      for (int minuto = primeiroMinuto;
          minuto <= ultimoMinuto - duracao;
          minuto += INTERVALO_MINUTOS) {
        LocalTime inicio = LocalTime.ofSecondOfDay(minuto * 60L);
        LocalTime fim = LocalTime.ofSecondOfDay((minuto + duracao) * 60L);
        boolean ocupado = agendamentosDoDia.stream().anyMatch(a -> conflita(inicio, fim, a));

        if (!ocupado) {
          disponiveis.add(inicio.toString().substring(0, 5));
        }
      }
    }

    return disponiveis.stream().distinct().sorted().toList();
  }

  public boolean horarioDisponivel(Long empresaId, Long servicoId, LocalDate data, LocalTime hora) {
    return listarHorariosDisponiveis(empresaId, servicoId, data)
        .contains(hora.toString().substring(0, 5));
  }

  @Transactional
  public HorarioResponse criar(Long empresaId, HorarioRequest r) {
    if (r == null
        || r.diaSemana() == null
        || r.horaInicio() == null
        || r.horaFim() == null
        || !r.horaInicio().isBefore(r.horaFim())) {
      throw new IllegalArgumentException(
          "Informe o dia e uma faixa com início anterior ao término");
    }
    var e =
        empresas
            .findById(empresaId)
            .orElseThrow(() -> new IllegalArgumentException("Empresa não encontrada"));
    br.com.marquesautodetail.api.security.AcessoEmpresa.exigirProprietario(e);
    HorarioDisponivel h = new HorarioDisponivel();
    h.setEmpresa(e);
    h.setDiaSemana(r.diaSemana());
    h.setHoraInicio(r.horaInicio());
    h.setHoraFim(r.horaFim());
    h.setAtivo(true);
    return toResponse(repo.save(h));
  }

  @Transactional
  public void remover(Long id) {
    var h =
        repo.findById(id).orElseThrow(() -> new IllegalArgumentException("Horário não encontrado"));
    br.com.marquesautodetail.api.security.AcessoEmpresa.exigirProprietario(h.getEmpresa());
    h.setAtivo(false);
    repo.save(h);
  }

  private boolean conflita(LocalTime inicioNovo, LocalTime fimNovo, Agendamento existente) {
    int duracaoExistente =
        existente.getServico().getDuracaoMinutos() == null
            ? 60
            : existente.getServico().getDuracaoMinutos();
    LocalTime inicioExistente = existente.getHora();
    LocalTime fimExistente = inicioExistente.plusMinutes(duracaoExistente);
    return inicioNovo.isBefore(fimExistente) && fimNovo.isAfter(inicioExistente);
  }

  private HorarioResponse toResponse(HorarioDisponivel h) {
    return new HorarioResponse(
        h.getId(), h.getDiaSemana(), h.getHoraInicio(), h.getHoraFim(), h.getAtivo());
  }
}
