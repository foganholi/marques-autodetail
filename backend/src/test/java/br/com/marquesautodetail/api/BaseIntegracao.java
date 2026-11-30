package br.com.marquesautodetail.api;

import static org.junit.jupiter.api.Assertions.*;

import br.com.marquesautodetail.api.agendamento.*;
import br.com.marquesautodetail.api.empresa.*;
import br.com.marquesautodetail.api.endereco.Endereco;
import br.com.marquesautodetail.api.horario.*;
import br.com.marquesautodetail.api.security.JwtService;
import br.com.marquesautodetail.api.servico.*;
import br.com.marquesautodetail.api.usuario.*;
import com.fasterxml.jackson.databind.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Fixture dos testes de integração: inicia Spring Boot em porta aleatória, usa PostgreSQL exclusivo
 * e recria os registros antes de cada teste. As chamadas atravessam HTTP, segurança, serviço e
 * persistência.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("integracao")
abstract class BaseIntegracao {
  @Autowired TestRestTemplate http;
  @Autowired ObjectMapper mapper;
  @Autowired JdbcTemplate jdbc;
  @Autowired UsuarioRepository usuarios;
  @Autowired EmpresaRepository empresas;
  @Autowired ServicoRepository servicos;
  @Autowired HorarioRepository horarios;
  @Autowired AgendamentoRepository reservas;
  @Autowired PasswordEncoder encoder;
  @Autowired JwtService jwt;
  Usuario clienteA, clienteB, donoA, donoB;
  Empresa empresaA, empresaB;
  Servico servicoA, servicoInativo, servicoB;
  LocalDate data;
  String tokenA, tokenB, tokenDonoA, tokenDonoB;
  static String hash;

  @BeforeEach
  void preparar() {
    http.getRestTemplate()
        .setRequestFactory(
            new org.springframework.http.client.JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newHttpClient()));
    jdbc.execute(
        "TRUNCATE TABLE avaliacoes, favoritos, agendamentos, horarios_disponiveis, servicos,"
            + " empresas, enderecos, usuarios RESTART IDENTITY CASCADE");
    if (hash == null) hash = encoder.encode("senha-integracao-123");
    clienteA = usuario("Cliente A", "cliente.a@example.test", Role.CLIENTE);
    clienteB = usuario("Cliente B", "cliente.b@example.test", Role.CLIENTE);
    donoA = usuario("Empresa A", "dono.a@example.test", Role.EMPRESA);
    donoB = usuario("Empresa B", "dono.b@example.test", Role.EMPRESA);
    empresaA = empresa(donoA, "Empresa A");
    empresaB = empresa(donoB, "Empresa B");
    servicoA = servico(empresaA, "Lavagem A", true, 60);
    servicoInativo = servico(empresaA, "Inativo A", false, 60);
    servicoB = servico(empresaB, "Lavagem B", true, 60);
    data = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(2);
    faixa(empresaA, data.getDayOfWeek(), "09:00", "12:00");
    faixa(empresaB, data.getDayOfWeek(), "09:00", "12:00");
    tokenA = jwt.gerarToken(clienteA);
    tokenB = jwt.gerarToken(clienteB);
    tokenDonoA = jwt.gerarToken(donoA);
    tokenDonoB = jwt.gerarToken(donoB);
  }

  Usuario usuario(String nome, String email, Role role) {
    Usuario u = new Usuario();
    u.setNome(nome);
    u.setEmail(email);
    u.setSenha(hash);
    u.setRole(role);
    u.setTelefone("11999990000");
    u.setAtivo(true);
    return usuarios.save(u);
  }

  Empresa empresa(Usuario dono, String nome) {
    Empresa e = new Empresa();
    e.setUsuario(dono);
    e.setNomeFantasia(nome);
    e.setDescricao("Descrição de integração");
    e.setTelefone("11999990000");
    e.setCnpj("00000000000100");
    e.setFotoUrl("https://example.test/foto.png");
    e.setLatitude(-23.55);
    e.setLongitude(-46.63);
    e.setMediaAvaliacao(0.0);
    e.setAberta(true);
    Endereco end = new Endereco();
    end.setCep("00000000");
    end.setRua("Rua de teste");
    end.setNumero("10");
    end.setBairro("Centro");
    end.setCidade("São Paulo");
    end.setEstado("SP");
    e.setEndereco(end);
    return empresas.save(e);
  }

  Servico servico(Empresa e, String nome, boolean ativo, Integer duracao) {
    Servico s = new Servico();
    s.setEmpresa(e);
    s.setNome(nome);
    s.setDescricao("Serviço de teste");
    s.setPreco(new BigDecimal("80.00"));
    s.setDuracaoMinutos(duracao);
    s.setAtivo(ativo);
    return servicos.save(s);
  }

  HorarioDisponivel faixa(Empresa e, DayOfWeek dia, String inicio, String fim) {
    HorarioDisponivel h = new HorarioDisponivel();
    h.setEmpresa(e);
    h.setDiaSemana(dia);
    h.setHoraInicio(LocalTime.parse(inicio));
    h.setHoraFim(LocalTime.parse(fim));
    h.setAtivo(true);
    return horarios.save(h);
  }

  Agendamento reserva(Usuario c, Empresa e, Servico s, StatusAgendamento st, String hora) {
    Agendamento a = new Agendamento();
    a.setCliente(c);
    a.setEmpresa(e);
    a.setServico(s);
    a.setData(data);
    a.setHora(LocalTime.parse(hora));
    a.setStatus(st);
    a.setObservacao("Reserva de integração");
    return reservas.save(a);
  }

  ResponseEntity<String> req(HttpMethod method, String path, String token, Object body) {
    HttpHeaders h = new HttpHeaders();
    h.setContentType(MediaType.APPLICATION_JSON);
    if (token != null) h.setBearerAuth(token);
    try {
      return http.exchange(
          path,
          method,
          new HttpEntity<>(body == null ? null : mapper.writeValueAsString(body), h),
          String.class);
    } catch (Exception ex) {
      throw new AssertionError("Falha na requisição HTTP " + method + " " + path, ex);
    }
  }

  ResponseEntity<String> get(String path, String token) {
    return req(HttpMethod.GET, path, token, null);
  }

  ResponseEntity<String> post(String path, String token, Object body) {
    return req(HttpMethod.POST, path, token, body);
  }

  ResponseEntity<String> put(String path, String token, Object body) {
    return req(HttpMethod.PUT, path, token, body);
  }

  ResponseEntity<String> delete(String path, String token) {
    return req(HttpMethod.DELETE, path, token, null);
  }

  JsonNode json(ResponseEntity<String> r) {
    try {
      return mapper.readTree(r.getBody() == null ? "null" : r.getBody());
    } catch (Exception e) {
      throw new AssertionError(r.toString(), e);
    }
  }

  void status(int expected, ResponseEntity<String> r) {
    assertEquals(expected, r.getStatusCode().value(), r.getBody());
  }

  Map<String, Object> pedido(long e, long s, String hora) {
    return Map.of(
        "empresaId",
        e,
        "servicoId",
        s,
        "data",
        data.toString(),
        "hora",
        hora,
        "observacao",
        "Integração HTTP PostgreSQL");
  }

  Map<String, Object> avaliacao(Agendamento a, int nota) {
    return Map.of(
        "empresaId",
        a.getEmpresa().getId(),
        "agendamentoId",
        a.getId(),
        "nota",
        nota,
        "comentario",
        "Avaliação de teste");
  }

  String disponibilidade(long e, long s) {
    return "/empresas/" + e + "/horarios/disponiveis?servicoId=" + s + "&data=" + data;
  }

  void vazioOuRecusado(ResponseEntity<String> r) {
    assertTrue(
        r.getStatusCode().is4xxClientError()
            || (r.getStatusCode().is2xxSuccessful() && json(r).isArray() && json(r).isEmpty()),
        r.toString());
  }
}
