package br.com.marquesautodetail.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.marquesautodetail.api.agendamento.*;
import br.com.marquesautodetail.api.agendamento.dto.*;
import br.com.marquesautodetail.api.auth.*;
import br.com.marquesautodetail.api.auth.dto.*;
import br.com.marquesautodetail.api.avaliacao.*;
import br.com.marquesautodetail.api.avaliacao.dto.*;
import br.com.marquesautodetail.api.empresa.*;
import br.com.marquesautodetail.api.favorito.*;
import br.com.marquesautodetail.api.horario.*;
import br.com.marquesautodetail.api.security.JwtService;
import br.com.marquesautodetail.api.servico.*;
import br.com.marquesautodetail.api.servico.dto.*;
import br.com.marquesautodetail.api.usuario.*;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Testes unitários das regras da matriz CT001–CT072. Usa objetos reais dos serviços e Mockito para
 * controlar repositórios, autenticação e dependências externas.
 */
class PlanoEquipeHTest {
  UsuarioRepository usuarios;
  EmpresaRepository empresas;
  ServicoRepository servicos;
  AgendamentoRepository reservas;
  HorarioRepository faixas;
  AvaliacaoRepository avaliacoes;
  FavoritoRepository favoritos;
  PasswordEncoder encoder;
  JwtService jwt;
  AuthService auth;
  HorarioService horario;
  HorarioService disponibilidade;
  AgendamentoService agenda;
  ServicoService catalogo;
  AvaliacaoService avaliacao;
  FavoritoService favorito;
  Usuario cliente, dono;
  Empresa empresa, outra;
  Servico servico;
  Agendamento reserva;
  LocalDate referencia, data;
  static final String CHAVE = "chave-exclusiva-de-testes-equipe-h-12345678901234567890";

  @BeforeEach
  void preparar() {
    usuarios = mock(UsuarioRepository.class);
    empresas = mock(EmpresaRepository.class);
    servicos = mock(ServicoRepository.class);
    reservas = mock(AgendamentoRepository.class);
    faixas = mock(HorarioRepository.class);
    avaliacoes = mock(AvaliacaoRepository.class);
    favoritos = mock(FavoritoRepository.class);
    encoder = mock(PasswordEncoder.class);
    jwt = mock(JwtService.class);
    auth = new AuthService(usuarios, empresas, encoder, jwt, mock(AuthenticationManager.class));
    horario = new HorarioService(faixas, empresas, servicos, reservas);
    disponibilidade = mock(HorarioService.class);
    agenda = new AgendamentoService(reservas, usuarios, empresas, servicos, disponibilidade);
    catalogo = new ServicoService(servicos, empresas);
    avaliacao = new AvaliacaoService(avaliacoes, empresas, usuarios, reservas);
    favorito = new FavoritoService(favoritos, usuarios, empresas, mock(EmpresaService.class));
    cliente = new Usuario();
    cliente.setId(1L);
    cliente.setNome("Cliente A");
    cliente.setEmail("cliente.a@example.test");
    cliente.setRole(Role.CLIENTE);
    dono = new Usuario();
    dono.setId(2L);
    dono.setEmail("empresa.a@example.test");
    dono.setRole(Role.EMPRESA);
    empresa = new Empresa();
    empresa.setId(10L);
    empresa.setUsuario(dono);
    empresa.setNomeFantasia("Empresa A");
    outra = new Empresa();
    outra.setId(11L);
    outra.setUsuario(new Usuario());
    servico = new Servico();
    servico.setId(101L);
    servico.setNome("Lavagem");
    servico.setDescricao("Lavagem completa");
    servico.setPreco(new BigDecimal("80.50"));
    servico.setDuracaoMinutos(60);
    servico.setEmpresa(empresa);
    servico.setAtivo(true);
    referencia = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
    data = referencia.plusDays(1);
    reserva = new Agendamento();
    reserva.setId(30L);
    reserva.setCliente(cliente);
    reserva.setEmpresa(empresa);
    reserva.setServico(servico);
    reserva.setData(data);
    reserva.setHora(LocalTime.of(10, 0));
    reserva.setStatus(StatusAgendamento.PENDENTE);
    entrar(cliente);
    when(empresas.findById(10L)).thenReturn(Optional.of(empresa));
    when(empresas.bloquearParaAgendamento(10L)).thenReturn(Optional.of(empresa));
    when(servicos.findById(101L)).thenReturn(Optional.of(servico));
    when(reservas.findById(30L)).thenReturn(Optional.of(reserva));
    when(reservas.save(any())).thenAnswer(i -> i.getArgument(0));
    when(servicos.save(any())).thenAnswer(i -> i.getArgument(0));
    when(faixas.save(any())).thenAnswer(i -> i.getArgument(0));
    when(avaliacoes.save(any())).thenAnswer(i -> i.getArgument(0));
  }

  void entrar(Usuario u) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                u.getEmail(),
                null,
                List.of(
                    new org.springframework.security.core.authority.SimpleGrantedAuthority(
                        "ROLE_" + u.getRole().name()))));
    when(usuarios.findByEmail(u.getEmail())).thenReturn(Optional.of(u));
  }

  @AfterEach
  void limpar() {
    SecurityContextHolder.clearContext();
  }

  RegisterRequest cadastro() {
    return new RegisterRequest(
        "Cliente A", "cliente.a@example.test", "senha-teste", "11999990000", null, "00000000000191");
  }

  AgendamentoRequest pedido() {
    return new AgendamentoRequest(10L, 101L, data, LocalTime.of(10, 0), "Teste");
  }

  ServicoRequest novo(BigDecimal p, int d) {
    return new ServicoRequest("Lavagem", "Lavagem completa", p, d);
  }

  HorarioDisponivel expediente(LocalDate dia) {
    HorarioDisponivel h = new HorarioDisponivel();
    h.setId(50L);
    h.setEmpresa(empresa);
    h.setDiaSemana(dia.getDayOfWeek());
    h.setHoraInicio(LocalTime.of(9, 0));
    h.setHoraFim(LocalTime.of(12, 0));
    h.setAtivo(true);
    when(faixas.findByEmpresaIdAndDiaSemanaAndAtivoTrue(10L, dia.getDayOfWeek()))
        .thenReturn(List.of(h));
    return h;
  }

  List<String> horarios() {
    return horario.listarHorariosDisponiveis(10L, 101L, data);
  }

  void ocupar() {
    when(reservas.findByEmpresaAndDataAndStatusIn(eq(empresa), eq(data), anyList()))
        .thenReturn(List.of(reserva));
  }

  void transicao(StatusAgendamento origem, StatusAgendamento destino) {
    entrar(dono);
    reserva.setStatus(origem);
    var r = agenda.status(30L, destino);
    assertAll(
        () -> assertEquals(destino.name(), r.status()),
        () -> assertSame(cliente, reserva.getCliente()),
        () -> assertSame(servico, reserva.getServico()),
        () -> assertEquals(data, reserva.getData()),
        () -> assertEquals(LocalTime.of(10, 0), reserva.getHora()));
    verify(reservas).save(reserva);
  }

  JwtService jwtReal() {
    JwtService j = new JwtService();
    ReflectionTestUtils.setField(j, "secret", CHAVE);
    ReflectionTestUtils.setField(j, "expirationMs", 60000L);
    return j;
  }

  @Test
  @DisplayName("CT001 - Recusar e-mail já cadastrado")
  void CT001() {
    when(usuarios.existsByEmail(cliente.getEmail())).thenReturn(true);
    assertThrows(IllegalArgumentException.class, () -> auth.cadastrarCliente(cadastro()));
    verify(usuarios, never()).save(any());
  }

  @Test
  @DisplayName("CT002 - Proteger a senha no cadastro")
  void CT002() {
    when(encoder.encode("senha-teste")).thenReturn("hash-controlado");
    auth.cadastrarCliente(cadastro());
    verify(usuarios)
        .save(
            argThat(
                u ->
                    "hash-controlado".equals(u.getSenha()) && !"senha-teste".equals(u.getSenha())));
  }

  @Test
  @DisplayName("CT003 - Recusar JWT expirado")
  void CT003() {
    String token =
        Jwts.builder()
            .subject(cliente.getEmail())
            .expiration(Date.from(Instant.now().minusSeconds(60)))
            .signWith(Keys.hmacShaKeyFor(CHAVE.getBytes(StandardCharsets.UTF_8)))
            .compact();
    assertThrows(ExpiredJwtException.class, () -> jwtReal().getEmail(token));
  }

  @Test
  @DisplayName("CT004 - Recusar assinatura inválida")
  void CT004() {
    String token =
        Jwts.builder()
            .subject(cliente.getEmail())
            .signWith(
                Keys.hmacShaKeyFor(
                    "outra-chave-exclusiva-1234567890123456789012345678901234"
                        .getBytes(StandardCharsets.UTF_8)))
            .compact();
    assertThrows(
        io.jsonwebtoken.security.SignatureException.class, () -> jwtReal().getEmail(token));
  }

  @Test
  @DisplayName("CT009 - Recusar agendamento por empresa")
  void CT009() {
    entrar(dono);
    assertThrows(IllegalArgumentException.class, () -> agenda.criar(pedido()));
    verify(reservas, never()).save(any());
  }

  @Test
  @DisplayName("CT010 - Negar alteração de serviço alheio")
  void CT010() {
    entrar(dono);
    servico.setEmpresa(outra);
    assertThrows(
        org.springframework.security.access.AccessDeniedException.class,
        () -> catalogo.atualizar(101L, novo(new BigDecimal("90"), 90)));
    assertEquals(new BigDecimal("80.50"), servico.getPreco());
    verify(servicos, never()).save(any());
  }

  @Test
  @DisplayName("CT011 - Negar exclusão de horário alheio")
  void CT011() {
    entrar(dono);
    HorarioDisponivel h = expediente(data);
    h.setEmpresa(outra);
    when(faixas.findById(50L)).thenReturn(Optional.of(h));
    assertThrows(
        org.springframework.security.access.AccessDeniedException.class,
        () -> horario.remover(50L));
    assertTrue(h.getAtivo());
    verify(faixas, never()).save(any());
  }

  @Test
  @DisplayName("CT012 - Negar cancelamento por outro cliente")
  void CT012() {
    Usuario b = new Usuario();
    b.setId(3L);
    b.setEmail("cliente.b@example.test");
    b.setRole(Role.CLIENTE);
    entrar(b);
    assertThrows(
        org.springframework.security.access.AccessDeniedException.class,
        () -> agenda.status(30L, StatusAgendamento.CANCELADO));
    assertEquals(StatusAgendamento.PENDENTE, reserva.getStatus());
    verify(reservas, never()).save(any());
  }

  @Test
  @DisplayName("CT019 - Vincular serviço à empresa informada")
  void CT019() {
    entrar(dono);
    catalogo.criar(10L, novo(new BigDecimal("80"), 60));
    verify(servicos)
        .save(
            argThat(
                s ->
                    s.getEmpresa() == empresa
                        && s.getAtivo()
                        && s.getNome().equals("Lavagem")
                        && s.getPreco().equals(new BigDecimal("80"))
                        && s.getDuracaoMinutos() == 60));
  }

  @Test
  @DisplayName("CT020 - Preservar dados do catálogo no DTO")
  void CT020() {
    var r = catalogo.toResponse(servico);
    assertAll(
        () -> assertEquals(101L, r.id()),
        () -> assertEquals("Lavagem", r.nome()),
        () -> assertEquals("Lavagem completa", r.descricao()),
        () -> assertEquals(new BigDecimal("80.50"), r.preco()),
        () -> assertEquals(60, r.duracaoMinutos()),
        () -> assertTrue(r.ativo()));
  }

  @Test
  @DisplayName("CT021 - Recusar preço negativo")
  void CT021() {
    assertThrows(
        IllegalArgumentException.class,
        () -> catalogo.criar(10L, novo(new BigDecimal("-0.01"), 60)));
    verify(servicos, never()).save(any());
  }

  @Test
  @DisplayName("CT022_zero - Recusar duração não positiva")
  void CT022_zero() {
    assertThrows(
        IllegalArgumentException.class, () -> catalogo.criar(10L, novo(new BigDecimal("80"), 0)));
    verify(servicos, never()).save(any());
  }

  @Test
  @DisplayName("CT022_negativa - Recusar duração não positiva")
  void CT022_negativa() {
    assertThrows(
        IllegalArgumentException.class, () -> catalogo.criar(10L, novo(new BigDecimal("80"), -30)));
    verify(servicos, never()).save(any());
  }

  @Test
  @DisplayName("CT027 - Gerar intervalos de 30 minutos")
  void CT027() {
    expediente(data);
    assertEquals(List.of("09:00", "09:30", "10:00", "10:30", "11:00"), horarios());
  }

  @Test
  @DisplayName("CT028 - Respeitar limite de fechamento")
  void CT028() {
    expediente(data);
    servico.setDuracaoMinutos(90);
    assertEquals(List.of("09:00", "09:30", "10:00", "10:30"), horarios());
  }

  @Test
  @DisplayName("CT029 - Retornar vazio em dia sem expediente")
  void CT029() {
    assertTrue(horarios().isEmpty());
  }

  @Test
  @DisplayName("CT030 - Recusar data passada")
  void CT030() {
    data = referencia.minusDays(1);
    expediente(data);
    assertTrue(horarios().isEmpty(), "Data passada deve retornar lista vazia");
  }

  @Test
  @DisplayName("CT031 - Excluir sobreposição com reserva ativa")
  void CT031() {
    expediente(data);
    reserva.setStatus(StatusAgendamento.PENDENTE);
    ocupar();
    assertEquals(List.of("09:00", "11:00"), horarios());
    verify(reservas)
        .findByEmpresaAndDataAndStatusIn(
            empresa, data, List.of(StatusAgendamento.PENDENTE, StatusAgendamento.CONFIRMADO));
  }

  @Test
  @DisplayName("CT032 - Liberar fronteira entre atendimentos")
  void CT032() {
    expediente(data);
    reserva.setHora(LocalTime.of(9, 0));
    reserva.setStatus(StatusAgendamento.CONFIRMADO);
    ocupar();
    assertTrue(horarios().contains("10:00"));
  }

  @Test
  @DisplayName("CT037 - Criar reserva para cliente autenticado")
  void CT037() {
    when(disponibilidade.horarioDisponivel(10L, 101L, data, LocalTime.of(10, 0))).thenReturn(true);
    agenda.criar(pedido());
    verify(empresas).bloquearParaAgendamento(10L);
    verify(reservas)
        .save(
            argThat(
                a ->
                    a.getCliente() == cliente
                        && a.getEmpresa() == empresa
                        && a.getServico() == servico
                        && a.getData().equals(data)
                        && a.getHora().equals(LocalTime.of(10, 0))
                        && a.getStatus() == StatusAgendamento.PENDENTE));
  }

  @Test
  @DisplayName("CT038 - Recusar horário indisponível")
  void CT038() {
    var e = assertThrows(IllegalArgumentException.class, () -> agenda.criar(pedido()));
    assertEquals("Horário indisponível para esta empresa, serviço ou data", e.getMessage());
    verify(disponibilidade).horarioDisponivel(10L, 101L, data, LocalTime.of(10, 0));
    verify(reservas, never()).save(any());
  }

  @Test
  @DisplayName("CT039 - Recusar empresa inexistente")
  void CT039() {
    when(empresas.bloquearParaAgendamento(10L)).thenReturn(Optional.empty());
    var e = assertThrows(IllegalArgumentException.class, () -> agenda.criar(pedido()));
    assertEquals("Empresa não encontrada", e.getMessage());
    verify(reservas, never()).save(any());
  }

  @Test
  @DisplayName("CT040 - Recusar serviço inexistente")
  void CT040() {
    when(servicos.findById(101L)).thenReturn(Optional.empty());
    var e = assertThrows(IllegalArgumentException.class, () -> agenda.criar(pedido()));
    assertEquals("Serviço não encontrado", e.getMessage());
    verify(reservas, never()).save(any());
  }

  @Test
  @DisplayName("CT047 - Confirmar pedido pendente")
  void CT047() {
    transicao(StatusAgendamento.PENDENTE, StatusAgendamento.CONFIRMADO);
  }

  @Test
  @DisplayName("CT048 - Recusar pedido pendente")
  void CT048() {
    transicao(StatusAgendamento.PENDENTE, StatusAgendamento.RECUSADO);
  }

  @Test
  @DisplayName("CT049 - Concluir atendimento confirmado")
  void CT049() {
    transicao(StatusAgendamento.CONFIRMADO, StatusAgendamento.CONCLUIDO);
  }

  @Test
  @DisplayName("CT050 - Reabrir somente mediante nova confirmação autorizada")
  void CT050() {
    entrar(dono);
    reserva.setStatus(StatusAgendamento.CANCELADO);
    var r = agenda.confirmar(30L, true);
    assertEquals("CONFIRMADO", r.status());
    verify(reservas).save(reserva);
  }

  @Test
  @DisplayName("CT055 - Recusar avaliação antes da conclusão")
  void CT055() {
    reserva.setStatus(StatusAgendamento.CONFIRMADO);
    assertThrows(
        IllegalArgumentException.class,
        () -> avaliacao.criar(new AvaliacaoRequest(10L, 30L, 5, "Teste")));
    verify(avaliacoes, never()).save(any());
  }

  @Test
  @DisplayName("CT056_zero - Recusar nota fora do intervalo")
  void CT056_zero() {
    reserva.setStatus(StatusAgendamento.CONCLUIDO);
    assertThrows(
        IllegalArgumentException.class,
        () -> avaliacao.criar(new AvaliacaoRequest(10L, 30L, 0, "Teste")));
    verify(avaliacoes, never()).save(any());
  }

  @Test
  @DisplayName("CT056_seis - Recusar nota fora do intervalo")
  void CT056_seis() {
    reserva.setStatus(StatusAgendamento.CONCLUIDO);
    assertThrows(
        IllegalArgumentException.class,
        () -> avaliacao.criar(new AvaliacaoRequest(10L, 30L, 6, "Teste")));
    verify(avaliacoes, never()).save(any());
  }

  @Test
  @DisplayName("CT057 - Calcular média corretamente")
  void CT057() {
    reserva.setStatus(StatusAgendamento.CONCLUIDO);
    Avaliacao a = new Avaliacao();
    a.setNota(3);
    Avaliacao b = new Avaliacao();
    b.setNota(4);
    when(avaliacoes.save(any()))
        .thenAnswer(
            i -> {
              Avaliacao nova = i.getArgument(0);
              when(avaliacoes.findByEmpresa(empresa)).thenReturn(List.of(a, b, nova));
              return nova;
            });
    avaliacao.criar(new AvaliacaoRequest(10L, 30L, 5, "Teste"));
    verify(empresas).save(argThat(e -> e.getMediaAvaliacao() == 4.0));
  }

  @Test
  @DisplayName("CT058 - Evitar favorito duplicado")
  void CT058() {
    Favorito f = new Favorito();
    f.setCliente(cliente);
    f.setEmpresa(empresa);
    when(favoritos.findByClienteAndEmpresa(cliente, empresa)).thenReturn(Optional.of(f));
    favorito.favoritar(10L);
    verify(favoritos, never()).save(any());
  }
}
