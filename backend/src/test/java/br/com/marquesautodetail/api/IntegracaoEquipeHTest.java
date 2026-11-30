package br.com.marquesautodetail.api;

import static org.junit.jupiter.api.Assertions.*;

import br.com.marquesautodetail.api.agendamento.*;
import br.com.marquesautodetail.api.empresa.*;
import br.com.marquesautodetail.api.horario.*;
import br.com.marquesautodetail.api.servico.*;
import br.com.marquesautodetail.api.usuario.*;
import com.fasterxml.jackson.databind.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;

/**
 * Testes de integração da matriz original. Verificam respostas HTTP e os efeitos reais no
 * PostgreSQL preparado por BaseIntegracao.
 */
/**
 * HTTP real, contexto Spring completo e PostgreSQL isolado. Nenhum serviço/repositório substituído.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("integracao")
class IntegracaoEquipeHTest extends BaseIntegracao {
  @Test
  void CT005_cadastrar_autenticar_e_consultar_identidade() {
    String email = "novo@example.test";
    var cad =
        post(
            "/auth/register/cliente",
            null,
            Map.of(
                "nome",
                "Novo Cliente",
                "email",
                email,
                "senha",
                "senha-integracao-123",
                "telefone",
                "11900000000"));
    status(200, cad);
    assertTrue(usuarios.existsByEmail(email));
    assertNotEquals("senha-integracao-123", usuarios.findByEmail(email).orElseThrow().getSenha());
    var login = post("/auth/login", null, Map.of("email", email, "senha", "senha-integracao-123"));
    status(200, login);
    String token = json(login).path("token").asText();
    assertFalse(token.isBlank());
    var me = get("/auth/me", token);
    status(200, me);
    assertEquals(email, json(me).path("email").asText());
    status(200, get("/agendamentos/me", token));
  }

  @Test
  void CT006_recusar_senha_incorreta_sem_emitir_token() {
    var r = post("/auth/login", null, Map.of("email", clienteA.getEmail(), "senha", "incorreta"));
    status(401, r);
    assertFalse(json(r).has("token"));
    status(401, get("/agendamentos/me", null));
  }

  @Test
  void CT007_bloquear_rota_privada_sem_token() {
    var r = get("/agendamentos/me", null);
    status(401, r);
    assertFalse(r.getBody() != null && r.getBody().contains(clienteA.getEmail()));
  }

  @Test
  void CT013_editar_proprio_perfil_e_persistir() {
    var r =
        put(
            "/empresas/" + empresaA.getId(),
            tokenDonoA,
            Map.of("descricao", "Descrição atualizada"));
    status(200, r);
    assertEquals(
        "Descrição atualizada", empresas.findById(empresaA.getId()).orElseThrow().getDescricao());
    assertEquals(
        "Descrição de integração",
        empresas.findById(empresaB.getId()).orElseThrow().getDescricao());
  }

  @Test
  void CT014_bloquear_atualizacao_cruzada_servico() {
    var r = put("/servicos/" + servicoB.getId(), tokenDonoA, Map.of("nome", "Nome indevido"));
    status(403, r);
    assertEquals("Lavagem B", servicos.findById(servicoB.getId()).orElseThrow().getNome());
  }

  @Test
  void CT015_isolar_agenda_da_outra_empresa() {
    reserva(clienteB, empresaB, servicoB, StatusAgendamento.PENDENTE, "10:00");
    var r = get("/empresas/" + empresaB.getId() + "/agendamentos", tokenDonoA);
    status(403, r);
    assertFalse(r.getBody() != null && r.getBody().contains("Cliente B"));
  }

  @Test
  void CT016_bloquear_avaliacao_de_atendimento_alheio() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.CONCLUIDO, "10:00");
    var r = post("/avaliacoes", tokenB, avaliacao(a, 5));
    status(403, r);
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM avaliacoes", Integer.class));
    assertEquals(0.0, empresas.findById(empresaA.getId()).orElseThrow().getMediaAvaliacao());
  }

  @Test
  void CT023_filtrar_catalogo_por_empresa_e_ativo() {
    var es = get("/empresas", null);
    status(200, es);
    assertEquals(2, json(es).size());
    status(200, get("/empresas/" + empresaA.getId(), null));
    var ss = get("/empresas/" + empresaA.getId() + "/servicos", null);
    status(200, ss);
    assertEquals(1, json(ss).size());
    assertEquals(servicoA.getId().longValue(), json(ss).get(0).path("id").asLong());
  }

  @Test
  void CT024_editar_preco_duracao_e_preservar_vinculo() {
    var r =
        put("/servicos/" + servicoA.getId(), tokenDonoA, Map.of("preco", 90, "duracaoMinutos", 90));
    status(200, r);
    var s = servicos.findById(servicoA.getId()).orElseThrow();
    assertEquals(0, new BigDecimal("90.00").compareTo(s.getPreco()));
    assertEquals(90, s.getDuracaoMinutos());
    assertEquals(empresaA.getId(), s.getEmpresa().getId());
  }

  @Test
  void CT025_desativar_servico_e_retirar_do_catalogo() {
    status(200, delete("/servicos/" + servicoA.getId(), tokenDonoA));
    assertFalse(servicos.findById(servicoA.getId()).orElseThrow().getAtivo());
    var r = get("/empresas/" + empresaA.getId() + "/servicos", null);
    status(200, r);
    assertTrue(json(r).isEmpty());
  }

  @Test
  void CT033_recusar_disponibilidade_de_servico_inativo() {
    vazioOuRecusado(get(disponibilidade(empresaA.getId(), servicoInativo.getId()), null));
  }

  @Test
  void CT034_recusar_disponibilidade_de_vinculo_cruzado() {
    vazioOuRecusado(get(disponibilidade(empresaA.getId(), servicoB.getId()), null));
  }

  @Test
  void CT035_aplicar_mudanca_de_expediente() {
    var lista = get("/empresas/" + empresaA.getId() + "/horarios", null);
    status(200, lista);
    long id = json(lista).get(0).path("id").asLong();
    status(200, delete("/horarios/" + id, tokenDonoA));
    status(
        200,
        post(
            "/empresas/" + empresaA.getId() + "/horarios",
            tokenDonoA,
            Map.of(
                "diaSemana",
                data.getDayOfWeek().name(),
                "horaInicio",
                "10:00",
                "horaFim",
                "12:00")));
    var r = get(disponibilidade(empresaA.getId(), servicoA.getId()), null);
    status(200, r);
    assertFalse(r.getBody().contains("09:00"));
    assertTrue(r.getBody().contains("10:00"));
  }

  @Test
  void CT041_persistir_reserva_com_relacionamentos_corretos() {
    var r = post("/agendamentos", tokenA, pedido(empresaA.getId(), servicoA.getId(), "10:00"));
    status(200, r);
    long id = json(r).path("id").asLong();
    var a = reservas.findById(id).orElseThrow();
    assertEquals(clienteA.getId(), a.getCliente().getId());
    assertEquals(empresaA.getId(), a.getEmpresa().getId());
    assertEquals(servicoA.getId(), a.getServico().getId());
    assertEquals(data, a.getData());
    assertEquals(LocalTime.of(10, 0), a.getHora());
    assertEquals(StatusAgendamento.PENDENTE, a.getStatus());
    var lista = get("/agendamentos/me", tokenA);
    status(200, lista);
    assertEquals(id, json(lista).get(0).path("id").asLong());
  }

  @Test
  void CT042_aceitar_uma_unica_reserva_na_disputa_concorrente() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      for (int rodada = 0; rodada < 5; rodada++) {
        jdbc.execute("TRUNCATE TABLE agendamentos RESTART IDENTITY CASCADE");
        CyclicBarrier barreira = new CyclicBarrier(2);
        Future<ResponseEntity<String>> a =
            pool.submit(
                () -> {
                  barreira.await(10, TimeUnit.SECONDS);
                  return post(
                      "/agendamentos", tokenA, pedido(empresaA.getId(), servicoA.getId(), "10:00"));
                });
        Future<ResponseEntity<String>> b =
            pool.submit(
                () -> {
                  barreira.await(10, TimeUnit.SECONDS);
                  return post(
                      "/agendamentos", tokenB, pedido(empresaA.getId(), servicoA.getId(), "10:00"));
                });
        var ra = a.get(30, TimeUnit.SECONDS);
        var rb = b.get(30, TimeUnit.SECONDS);
        int aceitas =
            (ra.getStatusCode().is2xxSuccessful() ? 1 : 0)
                + (rb.getStatusCode().is2xxSuccessful() ? 1 : 0);
        int rejeitadas =
            (ra.getStatusCode().is4xxClientError() ? 1 : 0)
                + (rb.getStatusCode().is4xxClientError() ? 1 : 0);
        int n =
            jdbc.queryForObject(
                "SELECT count(*) FROM agendamentos WHERE status IN ('PENDENTE','CONFIRMADO')",
                Integer.class);
        assertEquals(1, aceitas, "rodada " + rodada + " respostas " + ra + " e " + rb);
        assertEquals(1, rejeitadas);
        assertEquals(1, n);
      }
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void CT043_recusar_duplicidade_sequencial() {
    status(200, post("/agendamentos", tokenA, pedido(empresaA.getId(), servicoA.getId(), "10:00")));
    var r = post("/agendamentos", tokenB, pedido(empresaA.getId(), servicoA.getId(), "10:00"));
    assertTrue(r.getStatusCode().is4xxClientError(), r.toString());
    assertEquals(1, reservas.count());
  }

  @Test
  void CT044_recusar_reserva_com_servico_de_outra_empresa() {
    var r = post("/agendamentos", tokenA, pedido(empresaA.getId(), servicoB.getId(), "10:00"));
    assertTrue(r.getStatusCode().is4xxClientError(), r.toString());
    assertEquals(0, reservas.count());
  }

  @Test
  void CT051_cancelar_persistir_e_reabrir_so_com_nova_confirmacao() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    status(200, put("/agendamentos/" + a.getId() + "/cancelar", tokenA, null));
    assertEquals(
        StatusAgendamento.CANCELADO, reservas.findById(a.getId()).orElseThrow().getStatus());
    assertTrue(get("/agendamentos/me", tokenA).getBody().contains("CANCELADO"));
    status(400, put("/agendamentos/" + a.getId() + "/confirmar", tokenDonoA, null));
    status(200, put("/agendamentos/" + a.getId() + "/reabrir", tokenDonoA, null));
    assertEquals(
        StatusAgendamento.CONFIRMADO, reservas.findById(a.getId()).orElseThrow().getStatus());
  }

  @Test
  void CT052_liberar_disponibilidade_apos_cancelamento() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    assertFalse(
        get(disponibilidade(empresaA.getId(), servicoA.getId()), null).getBody().contains("10:00"));
    status(200, put("/agendamentos/" + a.getId() + "/cancelar", tokenA, null));
    assertTrue(
        get(disponibilidade(empresaA.getId(), servicoA.getId()), null).getBody().contains("10:00"));
  }

  @Test
  void CT053_recusar_conclusao_direta_de_pendente() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    var r = put("/agendamentos/" + a.getId() + "/concluir", tokenDonoA, null);
    status(400, r);
    assertEquals(
        StatusAgendamento.PENDENTE, reservas.findById(a.getId()).orElseThrow().getStatus());
  }

  @Test
  void CT059_impedir_segunda_avaliacao_sem_alterar_media() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.CONCLUIDO, "10:00");
    status(200, post("/avaliacoes", tokenA, avaliacao(a, 5)));
    var r = post("/avaliacoes", tokenA, avaliacao(a, 1));
    status(400, r);
    assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM avaliacoes", Integer.class));
    assertEquals(5.0, empresas.findById(empresaA.getId()).orElseThrow().getMediaAvaliacao());
  }

  @Test
  void CT060_aceitar_notas_limite_e_persistir_media_tres() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.CONCLUIDO, "09:00");
    var b = reserva(clienteA, empresaA, servicoA, StatusAgendamento.CONCLUIDO, "11:00");
    status(200, post("/avaliacoes", tokenA, avaliacao(a, 1)));
    status(200, post("/avaliacoes", tokenA, avaliacao(b, 5)));
    assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM avaliacoes", Integer.class));
    assertEquals(3.0, empresas.findById(empresaA.getId()).orElseThrow().getMediaAvaliacao());
    var list = get("/empresas/" + empresaA.getId() + "/avaliacoes", null);
    status(200, list);
    assertEquals(2, json(list).size());
  }

  @Test
  void CT061_favoritar_listar_e_remover_sem_duplicacao() {
    String path = "/favoritos/" + empresaA.getId();
    status(200, post(path, tokenA, null));
    status(200, post(path, tokenA, null));
    var r = get("/favoritos/me", tokenA);
    status(200, r);
    assertEquals(1, json(r).size());
    status(200, delete(path, tokenA));
    var vazio = get("/favoritos/me", tokenA);
    status(200, vazio);
    assertTrue(json(vazio).isEmpty());
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM favoritos", Integer.class));
  }
}
