package br.com.marquesautodetail.api.avaliacao;

import br.com.marquesautodetail.api.agendamento.*;
import br.com.marquesautodetail.api.avaliacao.dto.*;
import br.com.marquesautodetail.api.empresa.*;
import br.com.marquesautodetail.api.usuario.*;
import java.util.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Permite avaliar apenas um atendimento concluído do próprio cliente, valida a nota entre 1 e 5 e
 * recalcula a média da empresa.
 */
@Service
public class AvaliacaoService {
  private final AvaliacaoRepository repo;
  private final EmpresaRepository empresas;
  private final UsuarioRepository usuarios;
  private final AgendamentoRepository agendamentos;

  public AvaliacaoService(
      AvaliacaoRepository repo,
      EmpresaRepository empresas,
      UsuarioRepository usuarios,
      AgendamentoRepository agendamentos) {
    this.repo = repo;
    this.empresas = empresas;
    this.usuarios = usuarios;
    this.agendamentos = agendamentos;
  }

  private Usuario user() {
    return usuarios
        .findByEmail(SecurityContextHolder.getContext().getAuthentication().getName())
        .orElseThrow();
  }

  @Transactional
  public AvaliacaoResponse criar(AvaliacaoRequest r) {
    if (r.nota() == null || r.nota() < 1 || r.nota() > 5)
      throw new IllegalArgumentException("Nota deve estar entre 1 e 5");
    Usuario c = user();
    Empresa e =
        empresas
            .findById(r.empresaId())
            .orElseThrow(() -> new IllegalArgumentException("Empresa não encontrada"));
    Agendamento a =
        agendamentos
            .findById(r.agendamentoId())
            .orElseThrow(() -> new IllegalArgumentException("Agendamento não encontrado"));
    if (c.getRole() != Role.CLIENTE || !Objects.equals(c.getId(), a.getCliente().getId())) {
      throw new AccessDeniedException("Somente o cliente do atendimento pode avaliá-lo");
    }
    if (!Objects.equals(e.getId(), a.getEmpresa().getId()))
      throw new IllegalArgumentException("Empresa não corresponde ao atendimento");
    if (a.getStatus() != StatusAgendamento.CONCLUIDO)
      throw new IllegalArgumentException("Só é possível avaliar atendimento concluído");
    if (repo.existsByAgendamento(a)) throw new IllegalArgumentException("Atendimento já avaliado");
    Avaliacao av = new Avaliacao();
    av.setCliente(c);
    av.setEmpresa(e);
    av.setAgendamento(a);
    av.setNota(r.nota());
    av.setComentario(r.comentario());
    repo.save(av);
    atualizarMedia(e);
    return toResponse(av);
  }

  public List<AvaliacaoResponse> porEmpresa(Long id) {
    Empresa e = empresas.findById(id).orElseThrow();
    return repo.findByEmpresa(e).stream().map(this::toResponse).toList();
  }

  private void atualizarMedia(Empresa e) {
    var lista = repo.findByEmpresa(e);
    double media = lista.stream().mapToInt(Avaliacao::getNota).average().orElse(0);
    e.setMediaAvaliacao(Math.round(media * 10) / 10.0);
    empresas.save(e);
  }

  private AvaliacaoResponse toResponse(Avaliacao a) {
    return new AvaliacaoResponse(
        a.getId(),
        a.getCliente().getNome(),
        a.getEmpresa().getId(),
        a.getNota(),
        a.getComentario(),
        a.getCriadoEm());
  }
}
