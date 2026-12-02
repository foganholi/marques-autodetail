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
import org.springframework.http.*;

/**
 * Regressões de integração da API, incluindo autenticação, propriedade, concorrência e
 * persistência. Usa o mesmo ambiente isolado da fixture BaseIntegracao.
 */
class RegressoesIntegracaoEquipeHTest extends BaseIntegracao {
  @Test
  void EXI047_criacao_servico_exige_proprietario() {
    long antes = servicos.count();
    var body = Map.of("nome", "Indevido", "preco", 10, "duracaoMinutos", 60);
    for (String token : List.of(tokenA, tokenDonoB)) {
      status(403, post("/empresas/" + empresaA.getId() + "/servicos", token, body));
    }
    assertEquals(antes, servicos.count());
  }

  @Test
  void EXI048_criacao_horario_exige_proprietario() {
    long antes = horarios.count();
    var body = Map.of("diaSemana", "MONDAY", "horaInicio", "09:00", "horaFim", "12:00");
    for (String token : List.of(tokenA, tokenDonoB)) {
      status(403, post("/empresas/" + empresaA.getId() + "/horarios", token, body));
    }
    assertEquals(antes, horarios.count());
  }

  @Test
  void EXI046_faixasInvalidasRecusadasSemAlterarAgenda() {
    long initial = horarios.count();
    for (var times : List.of(List.of("14:00", "12:00"), List.of("12:00", "12:00"))) {
      var response =
          post(
              "/empresas/" + empresaA.getId() + "/horarios",
              tokenDonoA,
              Map.of(
                  "diaSemana",
                  data.getDayOfWeek().name(),
                  "horaInicio",
                  times.get(0),
                  "horaFim",
                  times.get(1)));
      status(400, response);
      assertTrue(json(response).has("erro"));
      assertEquals(initial, horarios.count());
    }
    var missing = new HashMap<String, Object>();
    missing.put("diaSemana", data.getDayOfWeek().name());
    missing.put("horaInicio", "09:00");
    status(400, post("/empresas/" + empresaA.getId() + "/horarios", tokenDonoA, missing));
    assertEquals(initial, horarios.count());
  }

  @Test
  void EXI001_cadastrar_empresa_com_endereco_e_autenticar() {
    var r =
        post(
            "/auth/register/empresa",
            null,
            Map.of(
                "nome",
                "Empresa Nova",
                "nomeFantasia",
                "Estética Nova",
                "cnpj",
                "00000000000191",
                "email",
                "nova@example.test",
                "senha",
                "senha-integracao-123",
                "telefone",
                "11955550000"));
    status(200, r);
    long id = json(r).path("empresaId").asLong();
    assertTrue(id > 0);
    var e = empresas.findById(id).orElseThrow();
    assertEquals("Estética Nova", e.getNomeFantasia());
    assertEquals("São Paulo", e.getEndereco().getCidade());
    var login =
        post(
            "/auth/login",
            null,
            Map.of("email", "nova@example.test", "senha", "senha-integracao-123"));
    status(200, login);
    var me = get("/auth/me", json(login).path("token").asText());
    status(200, me);
    assertEquals(id, json(me).path("empresaId").asLong());
  }

  @Test
  void EXI002_recusar_cadastro_com_email_duplicado() {
    var r =
        post(
            "/auth/register/cliente",
            null,
            Map.of("nome", "Outro", "email", clienteA.getEmail(), "senha", "senha-integracao-123"));
    status(400, r);
    assertEquals(4, usuarios.count());
  }

  @Test
  void EXI003_validar_campos_obrigatorios_do_cadastro() {
    var r =
        post("/auth/register/cliente", null, Map.of("nome", "", "email", "sem-email", "senha", ""));
    status(400, r);
    assertEquals(4, usuarios.count());
    assertTrue(json(r).has("erro"));
  }

  @Test
  void EXI004_listar_empresas_por_distancia_calculada() {
    var r = get("/empresas/proximas?lat=-23.55&lng=-46.63", null);
    status(200, r);
    assertEquals(2, json(r).size());
    assertEquals(0.0, json(r).get(0).path("distanciaKm").asDouble());
  }

  @Test
  void EXI005_atualizar_perfil_completo_e_consultar_dados() {
    Map<String, Object> body = new HashMap<>();
    body.put("nomeFantasia", "Elite A");
    body.put("descricao", "Perfil completo");
    body.put("telefone", "11912345678");
    body.put("cnpj", "11111111000111");
    body.put("cep", "11111111");
    body.put("rua", "Rua Nova");
    body.put("numero", "99");
    body.put("bairro", "Bairro Novo");
    body.put("cidade", "Cidade Nova");
    body.put("estado", "RJ");
    body.put("latitude", -22.9);
    body.put("longitude", -43.2);
    body.put("aberta", false);
    status(200, put("/empresas/" + empresaA.getId(), tokenDonoA, body));
    var r = get("/empresas/" + empresaA.getId(), null);
    status(200, r);
    assertEquals("Elite A", json(r).path("nomeFantasia").asText());
    assertEquals("Rua Nova, 99", json(r).path("endereco").asText());
    assertEquals("Bairro Novo", json(r).path("bairro").asText());
    assertFalse(json(r).path("aberta").asBoolean());
    var e = empresas.findById(empresaA.getId()).orElseThrow();
    assertEquals("11111111000111", e.getCnpj());
    assertEquals("11111111", e.getEndereco().getCep());
    assertEquals("Cidade Nova", e.getEndereco().getCidade());
    assertEquals("RJ", e.getEndereco().getEstado());
  }

  @Test
  void EXI006_usar_nome_da_empresa_quando_fantasia_ausente() {
    var r =
        post(
            "/auth/register/empresa",
            null,
            Map.of(
                "nome",
                "Nome Legal",
                "cnpj",
                "00000000000191",
                "email",
                "fallback@example.test",
                "senha",
                "senha-integracao-123"));
    status(200, r);
    var e = empresas.findById(json(r).path("empresaId").asLong()).orElseThrow();
    assertEquals("Nome Legal", e.getNomeFantasia());
  }

  @Test
  void EXI007_buscar_empresa_inexistente_sem_criar_registro() {
    status(400, get("/empresas/999999", null));
    assertEquals(2, empresas.count());
  }

  @Test
  void EXI008_criar_servico_da_empresa_e_consultar_catalogo() {
    var r =
        post(
            "/empresas/" + empresaA.getId() + "/servicos",
            tokenDonoA,
            Map.of(
                "nome",
                "Polimento",
                "descricao",
                "Descrição nova",
                "preco",
                190,
                "duracaoMinutos",
                120));
    status(200, r);
    var s = servicos.findById(json(r).path("id").asLong()).orElseThrow();
    assertEquals(empresaA.getId(), s.getEmpresa().getId());
    assertEquals("Polimento", s.getNome());
    assertEquals("Descrição nova", s.getDescricao());
    assertEquals(0, new BigDecimal("190").compareTo(s.getPreco()));
    assertTrue(s.getAtivo());
    assertEquals(2, json(get("/empresas/" + empresaA.getId() + "/servicos", null)).size());
  }

  @Test
  void EXI009_recusar_preco_negativo_na_api() {
    var r = put("/servicos/" + servicoA.getId(), tokenDonoA, Map.of("preco", -1));
    status(400, r);
    assertEquals(
        0,
        new BigDecimal("80.00")
            .compareTo(servicos.findById(servicoA.getId()).orElseThrow().getPreco()));
  }

  @Test
  void EXI010_recusar_duracao_zero_na_api() {
    status(400, put("/servicos/" + servicoA.getId(), tokenDonoA, Map.of("duracaoMinutos", 0)));
    assertEquals(60, servicos.findById(servicoA.getId()).orElseThrow().getDuracaoMinutos());
  }

  @Test
  void EXI011_recusar_servico_inexistente() {
    status(400, put("/servicos/999999", tokenDonoA, Map.of("nome", "Não existe")));
    status(400, delete("/servicos/999999", tokenDonoA));
  }

  @Test
  void EXI012_bloquear_remocao_de_horario_de_terceiro() {
    long id = horarios.findByEmpresaIdAndAtivoTrue(empresaB.getId()).get(0).getId();
    status(403, delete("/horarios/" + id, tokenDonoA));
    assertTrue(horarios.findById(id).orElseThrow().getAtivo());
  }

  @Test
  void EXI013_bloquear_jwt_invalido_na_cadeia_real() {
    status(401, get("/agendamentos/me", "token-invalido"));
  }

  @Test
  void EXI014_bloquear_jwt_expirado_na_cadeia_real() {
    var key =
        io.jsonwebtoken.security.Keys.hmacShaKeyFor(
            "chave-exclusiva-integracao-equipe-h-2026-12345678901234567890"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    String expired =
        io.jsonwebtoken.Jwts.builder()
            .subject(clienteA.getEmail())
            .issuedAt(new Date(System.currentTimeMillis() - 120000))
            .expiration(new Date(System.currentTimeMillis() - 60000))
            .signWith(key)
            .compact();
    status(401, get("/agendamentos/me", expired));
  }

  @Test
  void EXI015_cliente_nao_confirma_reserva() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    status(403, put("/agendamentos/" + a.getId() + "/confirmar", tokenA, null));
    assertEquals(
        StatusAgendamento.PENDENTE, reservas.findById(a.getId()).orElseThrow().getStatus());
  }

  @Test
  void EXI016_empresa_consulta_apenas_agenda_propria() {
    reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    reserva(clienteB, empresaB, servicoB, StatusAgendamento.PENDENTE, "10:00");
    var a = get("/agendamentos/me", tokenDonoA);
    status(200, a);
    assertEquals(1, json(a).size());
    assertEquals(empresaA.getId().longValue(), json(a).get(0).path("empresaId").asLong());
    var b = get("/empresas/" + empresaA.getId() + "/agendamentos", tokenDonoA);
    status(200, b);
    assertEquals(1, json(b).size());
  }

  @Test
  void EXI017_cliente_consulta_apenas_historico_proprio() {
    reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "09:00");
    reserva(clienteB, empresaA, servicoA, StatusAgendamento.PENDENTE, "11:00");
    var a = get("/agendamentos", tokenA);
    status(200, a);
    assertEquals(1, json(a).size());
    assertEquals("Cliente A", json(a).get(0).path("nomeCliente").asText());
  }

  @Test
  void EXI018_empresa_confirma_e_depois_conclui_reserva() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    status(200, put("/agendamentos/" + a.getId() + "/confirmar", tokenDonoA, null));
    assertEquals(
        StatusAgendamento.CONFIRMADO, reservas.findById(a.getId()).orElseThrow().getStatus());
    status(200, put("/agendamentos/" + a.getId() + "/concluir", tokenDonoA, null));
    assertEquals(
        StatusAgendamento.CONCLUIDO, reservas.findById(a.getId()).orElseThrow().getStatus());
  }

  @Test
  void EXI019_empresa_recusa_pedido_pendente() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    status(200, put("/agendamentos/" + a.getId() + "/recusar", tokenDonoA, null));
    assertEquals(
        StatusAgendamento.RECUSADO, reservas.findById(a.getId()).orElseThrow().getStatus());
  }

  @Test
  void EXI020_outra_empresa_nao_reabre_cancelado() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.CANCELADO, "10:00");
    status(403, put("/agendamentos/" + a.getId() + "/reabrir", tokenDonoB, null));
    assertEquals(
        StatusAgendamento.CANCELADO, reservas.findById(a.getId()).orElseThrow().getStatus());
  }

  @Test
  void EXI021_empresa_nao_agenda_como_cliente() {
    status(
        400,
        post("/agendamentos", tokenDonoA, pedido(empresaA.getId(), servicoA.getId(), "10:00")));
    assertEquals(0, reservas.count());
  }

  @Test
  void EXI022_agendamento_recusa_empresa_inexistente() {
    status(400, post("/agendamentos", tokenA, pedido(999999, servicoA.getId(), "10:00")));
    assertEquals(0, reservas.count());
  }

  @Test
  void EXI023_agendamento_recusa_servico_inexistente() {
    status(400, post("/agendamentos", tokenA, pedido(empresaA.getId(), 999999, "10:00")));
    assertEquals(0, reservas.count());
  }

  @Test
  void EXI024_disponibilidade_vazia_em_data_passada() {
    var r =
        get(
            "/empresas/"
                + empresaA.getId()
                + "/horarios/disponiveis?servicoId="
                + servicoA.getId()
                + "&data="
                + data.minusDays(10),
            null);
    status(200, r);
    assertTrue(json(r).isEmpty());
  }

  @Test
  void EXI025_disponibilidade_vazia_sem_expediente_no_dia() {
    var r =
        get(
            "/empresas/"
                + empresaA.getId()
                + "/horarios/disponiveis?servicoId="
                + servicoA.getId()
                + "&data="
                + data.plusDays(1),
            null);
    status(200, r);
    assertTrue(json(r).isEmpty());
  }

  @Test
  void EXI026_duracao_legada_nula_usa_intervalo_de_sessenta() {
    jdbc.update("UPDATE servicos SET duracao_minutos=NULL WHERE id=?", servicoA.getId());
    var r = get(disponibilidade(empresaA.getId(), servicoA.getId()), null);
    status(200, r);
    assertTrue(r.getBody().contains("11:00"));
    assertFalse(r.getBody().contains("11:30"));
  }

  @Test
  void EXI027_duracao_invalida_persistida_e_recusada() {
    jdbc.update("UPDATE servicos SET duracao_minutos=0 WHERE id=?", servicoA.getId());
    status(400, get(disponibilidade(empresaA.getId(), servicoA.getId()), null));
  }

  @Test
  void EXI028_conflito_parcial_preserva_limites_do_intervalo() {
    reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "09:30");
    var r = get(disponibilidade(empresaA.getId(), servicoA.getId()), null);
    status(200, r);
    assertFalse(r.getBody().contains("09:00"));
    assertFalse(r.getBody().contains("09:30"));
    assertFalse(r.getBody().contains("10:00"));
    assertTrue(r.getBody().contains("10:30"));
  }

  @Test
  void EXI029_avaliacao_de_atendimento_pendente_e_recusada() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    status(400, post("/avaliacoes", tokenA, avaliacao(a, 5)));
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM avaliacoes", Integer.class));
  }

  @Test
  void EXI030_avaliacao_abaixo_do_limite_e_recusada() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.CONCLUIDO, "10:00");
    status(400, post("/avaliacoes", tokenA, avaliacao(a, 0)));
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM avaliacoes", Integer.class));
  }

  @Test
  void EXI031_avaliacao_acima_do_limite_e_recusada() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.CONCLUIDO, "10:00");
    status(400, post("/avaliacoes", tokenA, avaliacao(a, 6)));
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM avaliacoes", Integer.class));
  }

  @Test
  void EXI032_bloquear_atualizacao_do_perfil_de_outra_empresa() {
    status(
        403, put("/empresas/" + empresaB.getId(), tokenDonoA, Map.of("nomeFantasia", "Indevido")));
    assertEquals("Empresa B", empresas.findById(empresaB.getId()).orElseThrow().getNomeFantasia());
  }

  @Test
  void EXI033_persistir_e_reler_atributos_das_entidades() {
    var u = usuarios.findById(clienteA.getId()).orElseThrow();
    assertEquals("Cliente A", u.getNome());
    assertEquals("cliente.a@example.test", u.getEmail());
    assertEquals(Role.CLIENTE, u.getRole());
    assertEquals("11999990000", u.getTelefone());
    assertTrue(u.getAtivo());
    assertNotNull(u.getCriadoEm());
    assertTrue(encoder.matches("senha-integracao-123", u.getSenha()));
    var e = empresas.findById(empresaA.getId()).orElseThrow();
    assertEquals(donoA.getId(), e.getUsuario().getId());
    assertEquals("Descrição de integração", e.getDescricao());
    assertEquals("11999990000", e.getTelefone());
    assertEquals("00000000000100", e.getCnpj());
    assertEquals("https://example.test/foto.png", e.getFotoUrl());
    assertEquals(-23.55, e.getLatitude());
    assertEquals(-46.63, e.getLongitude());
    assertTrue(e.getAberta());
    assertEquals(0.0, e.getMediaAvaliacao());
    var end = e.getEndereco();
    assertNotNull(end.getId());
    assertEquals("00000000", end.getCep());
    assertEquals("Rua de teste", end.getRua());
    assertEquals("10", end.getNumero());
    assertEquals("Centro", end.getBairro());
    assertEquals("São Paulo", end.getCidade());
    assertEquals("SP", end.getEstado());
    var s = servicos.findById(servicoA.getId()).orElseThrow();
    assertEquals("Serviço de teste", s.getDescricao());
    assertEquals(60, s.getDuracaoMinutos());
    assertTrue(s.getAtivo());
    assertEquals(empresaA.getId(), s.getEmpresa().getId());
    var h = horarios.findByEmpresaIdAndAtivoTrue(empresaA.getId()).get(0);
    assertEquals(data.getDayOfWeek(), h.getDiaSemana());
    assertEquals(LocalTime.of(9, 0), h.getHoraInicio());
    assertEquals(LocalTime.of(12, 0), h.getHoraFim());
    assertTrue(h.getAtivo());
    assertEquals(empresaA.getId(), h.getEmpresa().getId());
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    a = reservas.findById(a.getId()).orElseThrow();
    assertNotNull(a.getCriadoEm());
    assertEquals("Reserva de integração", a.getObservacao());
    assertEquals(clienteA.getId(), a.getCliente().getId());
    assertEquals(empresaA.getId(), a.getEmpresa().getId());
    assertEquals(servicoA.getId(), a.getServico().getId());
  }

  @Test
  void EXI034_empresa_nao_usa_favoritos_de_cliente() {
    status(400, post("/favoritos/" + empresaA.getId(), tokenDonoA, null));
    status(400, get("/favoritos/me", tokenDonoA));
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM favoritos", Integer.class));
  }

  @Test
  void EXI035_favorito_recusa_empresa_inexistente() {
    status(400, post("/favoritos/999999", tokenA, null));
    status(400, delete("/favoritos/999999", tokenA));
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM favoritos", Integer.class));
  }

  @Test
  void EXI036_login_recusa_conta_inativa() {
    jdbc.update("UPDATE usuarios SET ativo=false WHERE id=?", clienteA.getId());
    var r =
        post(
            "/auth/login",
            null,
            Map.of("email", clienteA.getEmail(), "senha", "senha-integracao-123"));
    status(401, r);
    assertFalse(json(r).has("token"));
  }

  @Test
  void EXI037_cadeia_recusa_authorization_de_outro_esquema() {
    HttpHeaders h = new HttpHeaders();
    h.set("Authorization", "Basic Zm9vOmJhcg==");
    var r = http.exchange("/agendamentos/me", HttpMethod.GET, new HttpEntity<>(h), String.class);
    status(401, r);
  }

  @Test
  void EXI038_cadeia_recusa_jwt_sem_identidade() {
    var key =
        io.jsonwebtoken.security.Keys.hmacShaKeyFor(
            "chave-exclusiva-integracao-equipe-h-2026-12345678901234567890"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    String semIdentidade =
        io.jsonwebtoken.Jwts.builder()
            .claim("role", "CLIENTE")
            .expiration(new Date(System.currentTimeMillis() + 60000))
            .signWith(key)
            .compact();
    status(401, get("/agendamentos/me", semIdentidade));
  }

  @Test
  void EXI039_cadastro_empresa_fantasia_em_branco_usa_nome() {
    var r =
        post(
            "/auth/register/empresa",
            null,
            Map.of(
                "nome",
                "Nome Cadastrado",
                "nomeFantasia",
                "   ",
                "cnpj",
                "00000000000191",
                "email",
                "branco@example.test",
                "senha",
                "senha-integracao-123"));
    status(200, r);
    assertEquals(
        "Nome Cadastrado",
        empresas.findById(json(r).path("empresaId").asLong()).orElseThrow().getNomeFantasia());
  }

  @Test
  void EXI040_conflito_com_duracao_legada_nula_usa_sessenta_minutos() {
    jdbc.update("UPDATE servicos SET duracao_minutos=NULL WHERE id=?", servicoA.getId());
    reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    var r = get(disponibilidade(empresaA.getId(), servicoA.getId()), null);
    status(200, r);
    assertFalse(r.getBody().contains("10:00"));
    assertTrue(r.getBody().contains("11:00"));
  }

  @Test
  void EXI041_avaliacao_recusa_nota_nula() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.CONCLUIDO, "10:00");
    Map<String, Object> body = new HashMap<>(avaliacao(a, 5));
    body.put("nota", null);
    status(400, post("/avaliacoes", tokenA, body));
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM avaliacoes", Integer.class));
  }

  @Test
  void EXI042_empresa_nao_avalia_atendimento_de_cliente() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.CONCLUIDO, "10:00");
    status(403, post("/avaliacoes", tokenDonoA, avaliacao(a, 5)));
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM avaliacoes", Integer.class));
  }

  @Test
  void EXI043_avaliacao_recusa_empresa_diferente_do_atendimento() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.CONCLUIDO, "10:00");
    Map<String, Object> body = new HashMap<>(avaliacao(a, 5));
    body.put("empresaId", empresaB.getId());
    status(400, post("/avaliacoes", tokenA, body));
    assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM avaliacoes", Integer.class));
  }

  @Test
  void EXI044_cliente_nao_cancela_reserva_de_outro_cliente() {
    var a = reserva(clienteA, empresaA, servicoA, StatusAgendamento.PENDENTE, "10:00");
    status(403, put("/agendamentos/" + a.getId() + "/cancelar", tokenB, null));
    assertEquals(
        StatusAgendamento.PENDENTE, reservas.findById(a.getId()).orElseThrow().getStatus());
  }

  @Test
  void EXI045_edicao_parcial_preserva_preco_e_duracao() {
    status(200, put("/servicos/" + servicoA.getId(), tokenDonoA, Map.of("nome", "Novo Nome")));
    var s = servicos.findById(servicoA.getId()).orElseThrow();
    assertEquals("Novo Nome", s.getNome());
    assertEquals(0, new BigDecimal("80.00").compareTo(s.getPreco()));
    assertEquals(60, s.getDuracaoMinutos());
  }
}
