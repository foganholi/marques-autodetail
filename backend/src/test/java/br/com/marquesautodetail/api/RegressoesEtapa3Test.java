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
import br.com.marquesautodetail.api.config.*;
import br.com.marquesautodetail.api.empresa.*;
import br.com.marquesautodetail.api.empresa.dto.*;
import br.com.marquesautodetail.api.favorito.*;
import br.com.marquesautodetail.api.horario.*;
import br.com.marquesautodetail.api.horario.dto.*;
import br.com.marquesautodetail.api.security.*;
import br.com.marquesautodetail.api.servico.*;
import br.com.marquesautodetail.api.servico.dto.*;
import br.com.marquesautodetail.api.usuario.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.MethodParameter;
import org.springframework.mock.web.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.validation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;

/**
 * Regressões unitárias de autorização, agenda, contratos e tratamento de exceções. Cada teste
 * protege uma condição específica do código dos serviços.
 */
class RegressoesEtapa3Test {
  @Test
  void EX038_faixasInvalidasNaoSaoPersistidas() {
    var repo = mock(HorarioRepository.class);
    var empresas = mock(EmpresaRepository.class);
    var servicos = mock(ServicoRepository.class);
    var agendamentos = mock(AgendamentoRepository.class);
    var service = new HorarioService(repo, empresas, servicos, agendamentos);
    for (HorarioRequest request :
        java.util.Arrays.asList(
            null,
            new HorarioRequest(null, LocalTime.of(9, 0), LocalTime.of(12, 0)),
            new HorarioRequest(DayOfWeek.MONDAY, null, LocalTime.of(12, 0)),
            new HorarioRequest(DayOfWeek.MONDAY, LocalTime.of(9, 0), null),
            new HorarioRequest(DayOfWeek.MONDAY, LocalTime.of(12, 0), LocalTime.of(12, 0)),
            new HorarioRequest(DayOfWeek.MONDAY, LocalTime.of(14, 0), LocalTime.of(12, 0)))) {
      assertThrows(IllegalArgumentException.class, () -> service.criar(1L, request));
    }
    verifyNoInteractions(repo, empresas, servicos, agendamentos);
  }

  PlanoEquipeHTest f;

  @BeforeEach
  void preparar() {
    f = new PlanoEquipeHTest();
    f.preparar();
  }

  @AfterEach
  void limpar() {
    f.limpar();
  }

  @Test
  void EX001_reaberturaSemNovaConfirmacaoPreservaCancelado() {
    f.entrar(f.dono);
    f.reserva.setStatus(StatusAgendamento.CANCELADO);
    assertThrows(IllegalArgumentException.class, () -> f.agenda.confirmar(30L, false));
    assertEquals(StatusAgendamento.CANCELADO, f.reserva.getStatus());
    verify(f.reservas, never()).save(any());
  }

  @Test
  void EX002_reaberturaPorOutraEmpresaRecusada() {
    f.entrar(f.dono);
    f.reserva.setEmpresa(f.outra);
    f.reserva.setStatus(StatusAgendamento.CANCELADO);
    assertThrows(AccessDeniedException.class, () -> f.agenda.confirmar(30L, true));
    verify(f.reservas, never()).save(any());
  }

  @Test
  void EX003_clienteCancelaPropriaReserva() {
    assertEquals("CANCELADO", f.agenda.status(30L, StatusAgendamento.CANCELADO).status());
    verify(f.reservas).save(f.reserva);
  }

  @Test
  void EX004_clienteNaoConfirmaReserva() {
    assertThrows(AccessDeniedException.class, () -> f.agenda.confirmar(30L, true));
  }

  @Test
  void EX005_catalogoProprioAtualizaEPreservaNulos() {
    f.entrar(f.dono);
    var r = f.catalogo.atualizar(101L, new ServicoRequest(null, null, new BigDecimal("90"), null));
    assertEquals("Lavagem", r.nome());
    assertEquals("Lavagem completa", r.descricao());
    assertEquals(60, r.duracaoMinutos());
    assertEquals(new BigDecimal("90"), r.preco());
  }

  @Test
  void EX006_remocaoLogicaServicoProprio() {
    f.entrar(f.dono);
    f.catalogo.remover(101L);
    assertFalse(f.servico.getAtivo());
    verify(f.servicos).save(f.servico);
  }

  @Test
  void EX007_servicoInexistenteNaoAltera() {
    assertThrows(
        IllegalArgumentException.class,
        () -> f.catalogo.atualizar(999L, f.novo(BigDecimal.ONE, 60)));
    assertThrows(IllegalArgumentException.class, () -> f.catalogo.remover(999L));
  }

  @Test
  void EX008_precoZeroAceitoDuracaoPositiva() {
    f.entrar(f.dono);
    assertEquals(BigDecimal.ZERO, f.catalogo.criar(10L, f.novo(BigDecimal.ZERO, 1)).preco());
  }

  @Test
  void EX009_precoEDuracaoInvalidosNaAtualizacao() {
    f.entrar(f.dono);
    assertThrows(
        IllegalArgumentException.class,
        () -> f.catalogo.atualizar(101L, f.novo(BigDecimal.valueOf(-1), 60)));
    assertThrows(
        IllegalArgumentException.class,
        () -> f.catalogo.atualizar(101L, f.novo(BigDecimal.ONE, 0)));
    assertEquals(new BigDecimal("80.50"), f.servico.getPreco());
  }

  @Test
  void EX010_catalogoListaSomenteRepositorioDeAtivos() {
    when(f.servicos.findByEmpresaIdAndAtivoTrue(10L)).thenReturn(List.of(f.servico));
    assertEquals(101L, f.catalogo.listarPorEmpresa(10L).get(0).id());
  }

  @Test
  void EX011_horarioProprioPodeSerDesativado() {
    f.entrar(f.dono);
    var h = f.expediente(f.data);
    when(f.faixas.findById(50L)).thenReturn(Optional.of(h));
    f.horario.remover(50L);
    assertFalse(h.getAtivo());
    verify(f.faixas).save(h);
  }

  @Test
  void EX012_criaEOrdenaExpediente() {
    f.entrar(f.dono);
    var hr = new HorarioRequest(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0));
    var r = f.horario.criar(10L, hr);
    assertTrue(r.ativo());
    assertEquals(hr.horaInicio(), r.horaInicio());
    var h = f.expediente(f.data);
    when(f.faixas.findByEmpresaIdAndAtivoTrue(10L)).thenReturn(List.of(h));
    assertEquals(h.getHoraFim(), f.horario.listar(10L).get(0).horaFim());
  }

  @Test
  void EX013_horariosAusenciasEInvalidos() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            f.horario.criar(
                999L, new HorarioRequest(DayOfWeek.MONDAY, LocalTime.NOON, LocalTime.MAX)));
    assertThrows(IllegalArgumentException.class, () -> f.horario.remover(999L));
    assertTrue(f.horario.listarHorariosDisponiveis(10L, 101L, null).isEmpty());
    f.expediente(f.data);
    f.servico.setDuracaoMinutos(0);
    assertThrows(IllegalArgumentException.class, () -> f.horarios());
  }

  @Test
  void EX014_duracaoPadraoEConsultaUnitaria() {
    f.expediente(f.data);
    f.servico.setDuracaoMinutos(null);
    assertTrue(f.horario.horarioDisponivel(10L, 101L, f.data, LocalTime.of(9, 0)));
    assertFalse(f.horario.horarioDisponivel(10L, 101L, f.data, LocalTime.of(8, 0)));
    f.ocupar();
    assertFalse(f.horario.horarioDisponivel(10L, 101L, f.data, LocalTime.of(10, 0)));
  }

  @Test
  void EX015_listasClienteEmpresaEValidacaoAusencia() {
    when(f.reservas.findByClienteOrderByDataDescHoraDesc(f.cliente)).thenReturn(List.of(f.reserva));
    assertEquals(30L, f.agenda.meus().get(0).id());
    f.entrar(f.dono);
    when(f.empresas.findByUsuario(f.dono)).thenReturn(Optional.of(f.empresa));
    when(f.reservas.findByEmpresaOrderByDataDescHoraDesc(f.empresa)).thenReturn(List.of(f.reserva));
    assertEquals(1, f.agenda.meus().size());
    assertEquals(1, f.agenda.porEmpresa(10L).size());
    assertThrows(IllegalArgumentException.class, () -> f.agenda.porEmpresa(999L));
    assertThrows(
        IllegalArgumentException.class, () -> f.agenda.status(999L, StatusAgendamento.CANCELADO));
  }

  @Test
  void EX016_favoritosIncluiListaRemove() {
    when(f.favoritos.findByClienteAndEmpresa(f.cliente, f.empresa)).thenReturn(Optional.empty());
    f.favorito.favoritar(10L);
    var cap = ArgumentCaptor.forClass(Favorito.class);
    verify(f.favoritos).save(cap.capture());
    assertSame(f.cliente, cap.getValue().getCliente());
    when(f.favoritos.findByCliente(f.cliente)).thenReturn(List.of(cap.getValue()));
    assertEquals(1, f.favorito.listar().size());
    f.favorito.remover(10L);
    verify(f.favoritos).deleteByClienteAndEmpresa(f.cliente, f.empresa);
  }

  @Test
  void EX017_favoritosSomenteCliente() {
    f.entrar(f.dono);
    assertThrows(IllegalArgumentException.class, () -> f.favorito.favoritar(10L));
  }

  @Test
  void EX018_avaliacaoListaELimitesValidos() {
    f.reserva.setStatus(StatusAgendamento.CONCLUIDO);
    var a = new Avaliacao();
    a.setId(1L);
    a.setCliente(f.cliente);
    a.setEmpresa(f.empresa);
    a.setAgendamento(f.reserva);
    a.setNota(1);
    a.setComentario("Teste");
    when(f.avaliacoes.findByEmpresa(f.empresa)).thenReturn(List.of(a));
    assertEquals(1, f.avaliacao.porEmpresa(10L).get(0).nota());
    assertEquals(5, f.avaliacao.criar(new AvaliacaoRequest(10L, 30L, 5, "Teste")).nota());
    assertThrows(
        IllegalArgumentException.class,
        () -> f.avaliacao.criar(new AvaliacaoRequest(10L, 30L, null, "Teste")));
  }

  @Test
  void EX019_cadastroEmpresaComNomeEFallback() {
    when(f.encoder.encode(anyString())).thenReturn("hash");
    when(f.empresas.save(any()))
        .thenAnswer(
            i -> {
              Empresa e = i.getArgument(0);
              e.setId(18L);
              return e;
            });
    var r =
        f.auth.cadastrarEmpresa(
            new RegisterRequest("Nome", "novo@example.test", "senha", "11", "Fantasia", "00000000000191"));
    assertEquals(18L, r.empresaId());
    assertEquals("EMPRESA", r.role());
    var cap = ArgumentCaptor.forClass(Empresa.class);
    verify(f.empresas).save(cap.capture());
    assertEquals("Fantasia", cap.getValue().getNomeFantasia());
    assertEquals("SP", cap.getValue().getEndereco().getEstado());
  }

  @Test
  void EX020_cadastroEmpresaSemFantasiaUsaNome() {
    f.auth.cadastrarEmpresa(f.cadastro());
    var cap = ArgumentCaptor.forClass(Empresa.class);
    verify(f.empresas).save(cap.capture());
    assertEquals("Cliente A", cap.getValue().getNomeFantasia());
  }

  @Test
  void EX021_loginRecuperaEmpresaEToken() {
    when(f.empresas.findByUsuario(f.cliente)).thenReturn(Optional.of(f.empresa));
    when(f.jwt.gerarToken(f.cliente)).thenReturn("token-teste");
    var r = f.auth.login(new LoginRequest(f.cliente.getEmail(), "senha"));
    assertEquals("token-teste", r.token());
    assertEquals(10L, r.empresaId());
  }

  @Test
  void EX022_empresaAtualizaCamposECalculaDistancia() {
    f.entrar(f.dono);
    var svc = new EmpresaService(f.empresas);
    when(f.empresas.save(any())).thenAnswer(i -> i.getArgument(0));
    var req =
        new EmpresaRequest(
            "Elite",
            "Descrição",
            "11",
            "cnpj",
            "cep",
            "Rua A",
            "1",
            "Bairro",
            "Cidade",
            "SP",
            -23.0,
            -46.0,
            true);
    var r = svc.atualizar(10L, req);
    assertEquals("Rua A, 1", r.endereco());
    assertEquals("Bairro", r.bairro());
    when(f.empresas.findAll()).thenReturn(List.of(f.empresa));
    var perto = svc.listarProximas(-23.0, -46.0).get(0);
    assertEquals(0.0, perto.distanciaKm());
    assertEquals("Elite", svc.buscarResponse(10L).nomeFantasia());
    assertThrows(IllegalArgumentException.class, () -> svc.buscar(999L));
  }

  @Test
  void EX023_empresaAtualizacaoParcialEPontosDistantes() {
    f.entrar(f.dono);
    var svc = new EmpresaService(f.empresas);
    when(f.empresas.save(any())).thenAnswer(i -> i.getArgument(0));
    f.empresa.setNomeFantasia("Preservar");
    f.empresa.setLatitude(-23.0);
    f.empresa.setLongitude(-46.0);
    assertNull(svc.toResponse(f.empresa, null, null).distanciaKm());
    assertEquals("", svc.toResponse(f.empresa, null, null).endereco());
    var req =
        new EmpresaRequest(
            null, null, null, null, null, null, null, null, null, null, null, null, null);
    assertEquals("Preservar", svc.atualizar(10L, req).nomeFantasia());
    assertTrue(svc.toResponse(f.empresa, -24.0, -46.0).distanciaKm() > 100);
  }

  @Test
  void EX024_seedCriaDadosCoerentesSemBanco() throws Exception {
    when(f.encoder.encode(anyString())).thenReturn("hash-teste");
    when(f.empresas.save(any()))
        .thenAnswer(
            i -> {
              Empresa e = i.getArgument(0);
              e.setId(10L);
              return e;
            });
    CommandLineRunner runner =
        ReflectionTestUtils.invokeMethod(
            new DataSeeder(), "seed", f.usuarios, f.empresas, f.servicos, f.faixas, f.encoder);
    runner.run();
    var cs = ArgumentCaptor.forClass(Servico.class);
    verify(f.servicos, times(4)).save(cs.capture());
    assertTrue(
        cs.getAllValues().stream()
            .allMatch(s -> s.getPreco().signum() > 0 && s.getDuracaoMinutos() > 0 && s.getAtivo()));
    var ch = ArgumentCaptor.forClass(HorarioDisponivel.class);
    verify(f.faixas, times(6)).save(ch.capture());
    assertTrue(ch.getAllValues().stream().allMatch(h -> h.getHoraFim().isAfter(h.getHoraInicio())));
    var ce = ArgumentCaptor.forClass(Empresa.class);
    verify(f.empresas).save(ce.capture());
    assertEquals("1000", ce.getValue().getEndereco().getNumero());
    assertEquals("Bela Vista", ce.getValue().getEndereco().getBairro());
    assertEquals("Av. Paulista", ce.getValue().getEndereco().getRua());
    assertEquals("São Paulo", ce.getValue().getEndereco().getCidade());
  }

  @Test
  void EX025_seedNaoDuplicaEmpresaOuHorarios() throws Exception {
    when(f.empresas.count()).thenReturn(1L);
    when(f.empresas.findAll()).thenReturn(List.of(f.empresa));
    when(f.faixas.findByEmpresaIdAndAtivoTrue(10L)).thenReturn(List.of(new HorarioDisponivel()));
    CommandLineRunner runner =
        ReflectionTestUtils.invokeMethod(
            new DataSeeder(), "seed", f.usuarios, f.empresas, f.servicos, f.faixas, f.encoder);
    runner.run();
    verify(f.empresas, never()).save(any());
    verify(f.servicos, never()).save(any());
    verify(f.faixas, never()).save(any());
  }

  @Test
  void EX026_jwtGeradoPermiteRecuperarIdentidade() {
    var j = f.jwtReal();
    String token = j.gerarToken(f.cliente);
    assertEquals(f.cliente.getEmail(), j.getEmail(token));
  }

  @Test
  void EX027_userDetailsAutoridadeEAtivacao() {
    f.cliente.setSenha("hash");
    var u = new CustomUserDetailsService(f.usuarios);
    assertTrue(u.loadUserByUsername(f.cliente.getEmail()).isEnabled());
    assertTrue(
        u.loadUserByUsername(f.cliente.getEmail()).getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_CLIENTE")));
    f.cliente.setAtivo(false);
    assertFalse(u.loadUserByUsername(f.cliente.getEmail()).isEnabled());
    assertThrows(
        UsernameNotFoundException.class, () -> u.loadUserByUsername("ausente@example.test"));
  }

  @Test
  void EX028_filtroJwtAutenticaEContinua() throws Exception {
    SecurityContextHolder.clearContext();
    var jwt = mock(JwtService.class);
    var uds = mock(CustomUserDetailsService.class);
    when(jwt.getEmail("token")).thenReturn("a@example.test");
    when(uds.loadUserByUsername("a@example.test"))
        .thenReturn(User.withUsername("a@example.test").password("hash").roles("CLIENTE").build());
    var filter = new JwtAuthFilter(jwt, uds);
    var req = new MockHttpServletRequest();
    req.addHeader("Authorization", "Bearer token");
    var res = new MockHttpServletResponse();
    var chain = mock(jakarta.servlet.FilterChain.class);
    filter.doFilter(req, res, chain);
    assertEquals(
        "a@example.test", SecurityContextHolder.getContext().getAuthentication().getName());
    verify(chain).doFilter(req, res);
  }

  @Test
  void EX029_filtroJwtInvalidoNaoAutenticaNemInterrompe() throws Exception {
    SecurityContextHolder.clearContext();
    var jwt = mock(JwtService.class);
    when(jwt.getEmail("ruim")).thenThrow(new IllegalArgumentException("inválido"));
    var filter = new JwtAuthFilter(jwt, mock(CustomUserDetailsService.class));
    var req = new MockHttpServletRequest();
    req.addHeader("Authorization", "Bearer ruim");
    var res = new MockHttpServletResponse();
    var chain = mock(jakarta.servlet.FilterChain.class);
    filter.doFilter(req, res, chain);
    assertNull(SecurityContextHolder.getContext().getAuthentication());
    verify(chain).doFilter(req, res);
  }

  @Test
  void EX030_filtroSemBearerMantemFluxo() throws Exception {
    SecurityContextHolder.clearContext();
    var jwt = mock(JwtService.class);
    var req = new MockHttpServletRequest();
    var res = new MockHttpServletResponse();
    var chain = mock(jakarta.servlet.FilterChain.class);
    new JwtAuthFilter(jwt, mock(CustomUserDetailsService.class)).doFilter(req, res, chain);
    verifyNoInteractions(jwt);
    verify(chain).doFilter(req, res);
  }

  @Test
  void EX031_acessoSemSessaoOuDonoNegado() {
    SecurityContextHolder.clearContext();
    assertThrows(AccessDeniedException.class, () -> AcessoEmpresa.exigirProprietario(f.empresa));
    f.entrar(f.dono);
    assertThrows(AccessDeniedException.class, () -> AcessoEmpresa.exigirProprietario(null));
    assertThrows(AccessDeniedException.class, () -> AcessoEmpresa.exigirProprietario(f.outra));
    assertDoesNotThrow(() -> AcessoEmpresa.exigirProprietario(f.empresa));
  }

  @Test
  void EX032_controllersAgendamentoEncaminhamOperacoes() {
    var svc = mock(AgendamentoService.class);
    var dto = f.pedido();
    var response =
        new AgendamentoResponse(
            30L,
            "Cliente",
            10L,
            "Empresa",
            101L,
            "Lavagem",
            LocalDate.of(2030, 1, 1),
            LocalTime.of(10, 0),
            "PENDENTE",
            null);
    when(svc.criar(dto)).thenReturn(response);
    when(svc.meus()).thenReturn(List.of(response));
    when(svc.porEmpresa(10L)).thenReturn(List.of(response));
    var c = new AgendamentoController(svc);
    assertSame(response, c.criar(dto));
    assertEquals(1, c.meus().size());
    assertEquals(1, c.meusLegado().size());
    c.confirmar(30L);
    c.recusar(30L);
    c.cancelar(30L);
    c.concluir(30L);
    assertEquals(1, new EmpresaAgendamentoController(svc).porEmpresa(10L).size());
    new ReaberturaController(svc).reabrir(30L);
    verify(svc).confirmar(30L, true);
    verify(svc).status(30L, StatusAgendamento.CANCELADO);
  }

  @Test
  void EX033_controllersCatalogoEHorarioPreservamParametros() {
    var svc = mock(ServicoService.class);
    var c = new ServicoController(svc);
    var r = f.novo(BigDecimal.ONE, 30);
    c.criar(10L, r);
    c.atualizar(101L, r);
    c.remover(101L);
    c.listar(10L);
    verify(svc).criar(10L, r);
    verify(svc).atualizar(101L, r);
    var hs = mock(HorarioService.class);
    var hc = new HorarioController(hs);
    var h = new HorarioRequest(DayOfWeek.MONDAY, LocalTime.NOON, LocalTime.MAX);
    hc.listar(10L);
    hc.listarDisponiveis(10L, 101L, f.data);
    hc.criar(10L, h);
    hc.remover(50L);
    verify(hs).listarHorariosDisponiveis(10L, 101L, f.data);
    verify(hs).remover(50L);
  }

  @Test
  void EX034_controllersEmpresaAvaliacaoFavoritos() {
    var es = mock(EmpresaService.class);
    var ec = new EmpresaController(es);
    ec.listar();
    ec.proximas(-23.0, -46.0);
    ec.buscar(10L);
    ec.atualizar(10L, null);
    verify(es).listarProximas(-23.0, -46.0);
    var av = mock(AvaliacaoService.class);
    var ac = new AvaliacaoController(av);
    var r = new AvaliacaoRequest(10L, 30L, 5, "Teste");
    ac.criar(r);
    ac.porEmpresa(10L);
    verify(av).criar(r);
    var fs = mock(FavoritoService.class);
    var fc = new FavoritoController(fs);
    fc.favoritar(10L);
    fc.meus();
    fc.remover(10L);
    verify(fs).remover(10L);
  }

  @Test
  void EX035_authControllerRetornaIdentidadeSemToken() {
    var svc = mock(AuthService.class);
    var c = new AuthController(svc, f.usuarios, f.empresas);
    var login = new LoginRequest("a@example.test", "senha");
    c.login(login);
    c.cliente(f.cadastro());
    c.empresa(f.cadastro());
    when(f.empresas.findByUsuario(f.cliente)).thenReturn(Optional.of(f.empresa));
    var r = c.me(() -> f.cliente.getEmail());
    assertEquals("", r.token());
    assertEquals(10L, r.empresaId());
    verify(svc).login(login);
  }

  @Test
  void EX036_mapeamentoErrosNaoFabricaSucesso() throws Exception {
    var h = new GlobalExceptionHandler();
    assertEquals(400, h.bad(new IllegalArgumentException("Inválido")).getStatusCode().value());
    assertEquals("Inválido", h.bad(new IllegalArgumentException("Inválido")).getBody().get("erro"));
    assertEquals(500, h.all(new Exception("Falha")).getStatusCode().value());
    var binding = new BeanPropertyBindingResult(new Object(), "entrada");
    binding.addError(new ObjectError("entrada", "Obrigatório"));
    var method = RegressoesEtapa3Test.class.getDeclaredMethod("argumento", String.class);
    var ex = new MethodArgumentNotValidException(new MethodParameter(method, 0), binding);
    assertEquals("Obrigatório", h.invalid(ex).getBody().get("erro"));
  }

  @Test
  void EX037_clienteNaoAlteraPerfilDaEmpresa() {
    var svc = new EmpresaService(f.empresas);
    String nome = f.empresa.getNomeFantasia();
    assertThrows(
        AccessDeniedException.class,
        () ->
            svc.atualizar(
                10L,
                new EmpresaRequest(
                    "Indevido",
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null)));
    assertEquals(nome, f.empresa.getNomeFantasia());
    verify(f.empresas, never()).save(any());
  }

  void argumento(String s) {}
}
