/**
 * Integração do cliente real Retrofit, OkHttp e Gson com MockWebServer. Confere cabeçalhos,
 * métodos, JSON, autenticação, timeout e tratamento das respostas HTTP.
 */
package br.com.equipeh

import android.content.Context
import android.content.SharedPreferences
import com.MatheusFoganholi.marquesautodetail.api.ApiService
import com.MatheusFoganholi.marquesautodetail.dto.*
import com.MatheusFoganholi.marquesautodetail.model.UserRole
import com.MatheusFoganholi.marquesautodetail.model.Usuario
import com.MatheusFoganholi.marquesautodetail.network.RetrofitClient
import com.MatheusFoganholi.marquesautodetail.util.SessionManager
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.*
import org.junit.Assert.*
import org.mockito.ArgumentMatchers.*
import org.mockito.Mockito.*
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Integração de Retrofit/OkHttp, contrato Gson, interceptor e servidor HTTP local.
 * Context/SharedPreferences são controlados por JVM; não se trata de um teste do APK.
 */
class ClienteHttpIntegracaoTest {
    private lateinit var server: MockWebServer
    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences
    private lateinit var editor: SharedPreferences.Editor
    private lateinit var api: ApiService
    private lateinit var session: SessionManager
    private val values = mutableMapOf<String, Any>()
    private val empresa =
        """{"id":10,"nomeFantasia":"Estética A","descricao":"Teste","telefone":"1100000000","endereco":"Rua A, 1","bairro":"Centro","latitude":-23.6,"longitude":-46.7,"mediaAvaliacao":5.0,"aberta":true,"distanciaKm":1.2}"""
    private val servico =
        """{"id":101,"nome":"Lavagem","descricao":"Completa","preco":80.5,"duracaoMinutos":60,"ativo":true}"""
    private val horario =
        """{"id":1,"diaSemana":"SEGUNDA","horaInicio":"09:00","horaFim":"18:00","ativo":true}"""
    private val reserva =
        """{"id":30,"nomeCliente":"Cliente A","empresaId":10,"empresaNome":"Estética A","servicoId":101,"servicoNome":"Lavagem","data":"2030-01-15","hora":"10:00","status":"PENDENTE","observacao":"Teste"}"""

    @Before
    fun preparar() {
        values.clear()
        server = MockWebServer()
        server.start()
        context = mock(Context::class.java)
        prefs = mock(SharedPreferences::class.java)
        editor = mock(SharedPreferences.Editor::class.java)
        `when`(context.applicationContext).thenReturn(context)
        `when`(context.getSharedPreferences("marques_session", Context.MODE_PRIVATE))
            .thenReturn(prefs)
        `when`(prefs.getString(anyString(), nullable(String::class.java))).thenAnswer {
            values[it.getArgument<String>(0)] as? String ?: it.getArgument<String?>(1)
        }
        `when`(prefs.getLong(anyString(), anyLong())).thenAnswer {
            values[it.getArgument<String>(0)] as? Long ?: it.getArgument<Long>(1)
        }
        `when`(prefs.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), nullable(String::class.java))).thenAnswer {
            val k = it.getArgument<String>(0)
            val v = it.getArgument<String?>(1)
            if (v == null) values.remove(k) else values[k] = v
            editor
        }
        `when`(editor.putLong(anyString(), anyLong())).thenAnswer {
            values[it.getArgument<String>(0)] = it.getArgument<Long>(1)
            editor
        }
        `when`(editor.clear()).thenAnswer {
            values.clear()
            editor
        }
        session = SessionManager(context)
        api = RetrofitClient.api(context, server.url("/api/").toString(), 250)
    }

    @After
    fun encerrar() {
        if (this::server.isInitialized) server.shutdown()
    }

    private fun enqueue(body: String, code: Int = 200) {
        server.enqueue(
            MockResponse()
                .setResponseCode(code)
                .setHeader("Content-Type", "application/json")
                .setBody(body)
        )
    }

    private fun request(method: String, path: String): RecordedRequest {
        val r = server.takeRequest(2, TimeUnit.SECONDS) ?: error("Requisição HTTP não recebida")
        assertEquals(method, r.method)
        assertEquals(path, r.path)
        return r
    }

    private fun authenticate() {
        session.salvarAuth(
            AuthResponse(
                "token-exclusivo-de-teste",
                1,
                "Cliente A",
                "a@example.test",
                "CLIENTE",
                null,
            )
        )
    }

    private fun <T> async(call: Call<T>): CompletableFuture<Response<T>> {
        val f = CompletableFuture<Response<T>>()
        call.enqueue(
            object : Callback<T> {
                override fun onResponse(c: Call<T>, r: Response<T>) {
                    f.complete(r)
                }

                override fun onFailure(c: Call<T>, t: Throwable) {
                    f.completeExceptionally(t)
                }
            }
        )
        return f
    }

    @Test(timeout = 15000)
    fun CT067_jsonValidoServicoPeloClienteReal() {
        enqueue("[$servico]")
        val response = api.listarServicosEmpresa(10).execute()
        assertTrue(response.isSuccessful)
        val s = response.body()!!.single()
        assertEquals(101L, s.id)
        assertEquals("Lavagem", s.nome)
        assertEquals("Completa", s.descricao)
        assertEquals(80.5, s.preco, 0.0)
        assertEquals(60, s.duracaoMinutos)
        assertEquals(true, s.ativo)
        request("GET", "/api/empresas/10/servicos")
    }

    @Test(timeout = 15000)
    fun CT068_jsonMalformadoNaoViraCatalogoValido() {
        enqueue("[{erro sem aspas]")
        try {
            api.listarServicosEmpresa(10).execute()
            fail("JSON inválido foi aceito")
        } catch (e: Exception) {
            assertTrue(
                "Origem da falha deve ser conversão JSON: ${e.javaClass}",
                e is IOException ||
                    e is com.google.gson.JsonParseException ||
                    e is IllegalStateException,
            )
        }
        request("GET", "/api/empresas/10/servicos")
    }

    @Test(timeout = 15000)
    fun CT068_tipoIncompativelEmPrecoRecusado() {
        enqueue("[{\"id\":101,\"nome\":\"Lavagem\",\"preco\":{},\"duracaoMinutos\":60}]")
        try {
            api.listarServicosEmpresa(10).execute()
            fail("Objeto aceito no campo numérico")
        } catch (e: Exception) {
            assertTrue(
                e is IOException ||
                    e is com.google.gson.JsonParseException ||
                    e is IllegalStateException
            )
        }
        request("GET", "/api/empresas/10/servicos")
    }

    @Test(timeout = 15000)
    fun CT069_erro500NaoProduzConfirmacaoNoCallback() {
        authenticate()
        enqueue("{\"erro\":\"Indisponível\"}", 500)
        val r =
            async(api.criarAgendamento(AgendamentoRequest(10, 101, "2030-01-15", "10:00", "Teste")))
                .get(3, TimeUnit.SECONDS)
        assertEquals(500, r.code())
        assertFalse(r.isSuccessful)
        assertNull(r.body())
        assertTrue(r.errorBody()!!.string().contains("Indisponível"))
        val req = request("POST", "/api/agendamentos")
        assertEquals("Bearer token-exclusivo-de-teste", req.getHeader("Authorization"))
        assertFalse(values.containsKey("agendamentoId"))
    }

    @Test(timeout = 15000)
    fun CT070_timeoutRealRespeitaConfiguracaoSemSucessoFalso() {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("[]")
                .setBodyDelay(2, TimeUnit.SECONDS)
        )
        val start = System.nanoTime()
        try {
            async(api.listarServicosEmpresa(10)).get(3, TimeUnit.SECONDS)
            fail("Esperado timeout, não sucesso")
        } catch (e: ExecutionException) {
            assertTrue(e.cause is SocketTimeoutException)
        }
        val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
        assertTrue(
            "Timeout de leitura 250 ms; tolerância de agendamento 150-2000 ms, observado $elapsed",
            elapsed in 150..2000,
        )
        request("GET", "/api/empresas/10/servicos")
    }

    @Test(timeout = 15000)
    fun ITH001_loginSessaoAutorizacaoELogoutIntegrados() {
        val auth =
            AuthResponse(
                "token-exclusivo-de-teste",
                1,
                "Cliente A",
                "a@example.test",
                "CLIENTE",
                null,
            )
        enqueue(
            """{"token":"token-exclusivo-de-teste","id":1,"nome":"Cliente A","email":"a@example.test","role":"CLIENTE","empresaId":null}"""
        )
        val r = api.login(LoginRequest("a@example.test", "senha-teste")).execute()
        assertEquals(auth, r.body())
        val login = request("POST", "/api/auth/login")
        assertNull(login.getHeader("Authorization"))
        assertTrue(login.body.readUtf8().contains("a@example.test"))
        session.salvarAuth(r.body()!!)
        assertEquals(1L, session.usuarioIdAtual())
        assertNull(session.empresaIdAtual())
        assertEquals("Cliente A", session.nomeAtual())
        assertEquals("a@example.test", session.emailAtual())
        assertEquals(UserRole.CLIENTE, session.roleAtual())
        enqueue("[]")
        api.listarMeusAgendamentos().execute()
        assertEquals(
            "Bearer token-exclusivo-de-teste",
            request("GET", "/api/agendamentos/me").getHeader("Authorization"),
        )
        session.limpar()
        enqueue("[]")
        api.listarFavoritos().execute()
        assertNull(request("GET", "/api/favoritos/me").getHeader("Authorization"))
        assertEquals(-1L, session.usuarioIdAtual())
        assertNull(session.empresaIdAtual())
        assertEquals("Usuário", session.nomeAtual())
        assertEquals("email@exemplo.com", session.emailAtual())
    }

    @Test(timeout = 15000)
    fun ITH002_cadastrosEPerfilDaEmpresaPeloHttp() {
        val json =
            """{"token":"empresa-token","id":2,"nome":"Dono A","email":"empresa@example.test","role":"EMPRESA","empresaId":10}"""
        enqueue(json)
        val auth =
            api.cadastrarEmpresa(
                    RegisterRequest(
                        "Dono A",
                        "empresa@example.test",
                        "senha",
                        "1100000000",
                        "Estética A",
                    )
                )
                .execute()
                .body()!!
        assertEquals(10L, auth.empresaId)
        session.salvarAuth(auth)
        assertEquals(UserRole.EMPRESA, session.roleAtual())
        assertEquals(10L, session.empresaIdAtual())
        assertTrue(
            request("POST", "/api/auth/register/empresa").body.readUtf8().contains("nomeFantasia")
        )
        enqueue(json)
        assertTrue(
            api.cadastrarCliente(RegisterRequest("Cliente B", "b@example.test", "senha"))
                .execute()
                .isSuccessful
        )
        request("POST", "/api/auth/register/cliente")
        enqueue("[$empresa]")
        val near = api.listarEmpresasProximas(-23.6, -46.7).execute().body()!!.single()
        assertEquals("Estética A", near.nomeFantasia)
        assertEquals(10L, near.id)
        assertEquals("Teste", near.descricao)
        assertEquals("Centro", near.bairro)
        assertEquals("Rua A, 1", near.endereco)
        assertEquals("1100000000", near.telefone)
        assertEquals(-23.6, near.latitude!!, 0.0)
        assertEquals(-46.7, near.longitude!!, 0.0)
        assertEquals(5.0, near.mediaAvaliacao!!, 0.0)
        assertEquals(1.2, near.distanciaKm!!, 0.0)
        assertEquals(true, near.aberta)
        request("GET", "/api/empresas/proximas?lat=-23.6&lng=-46.7")
        enqueue(empresa)
        assertEquals(near, api.buscarEmpresa(10).execute().body())
        request("GET", "/api/empresas/10")
        enqueue(empresa)
        val update =
            EmpresaRequest(
                "Estética A",
                "Teste",
                "1100000000",
                "123",
                "00000000",
                "Rua A",
                "1",
                "Centro",
                "São Paulo",
                "SP",
                -23.6,
                -46.7,
                true,
            )
        assertEquals(near, api.atualizarEmpresa(10, update).execute().body())
        val req = request("PUT", "/api/empresas/10")
        val body = req.body.readUtf8()
        assertTrue(body.contains("São Paulo"))
        assertEquals("Bearer empresa-token", req.getHeader("Authorization"))
    }

    @Test(timeout = 15000)
    fun ITH003_servicoCriarEditarRemoverMantemContratoHttp() {
        authenticate()
        val input = ServicoRequest("Lavagem", "Completa", 80.5, 60, true)
        enqueue(servico)
        val created = api.criarServico(10, input).execute().body()!!
        assertEquals(input.preco, created.preco, 0.0)
        assertTrue(request("POST", "/api/empresas/10/servicos").body.readUtf8().contains("80.5"))
        enqueue(servico)
        assertEquals(created, api.atualizarServico(101, input.copy()).execute().body())
        request("PUT", "/api/servicos/101")
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(api.removerServico(101).execute().isSuccessful)
        request("DELETE", "/api/servicos/101")
    }

    @Test(timeout = 15000)
    fun ITH004_horariosDisponibilidadeEExclusaoHttp() {
        authenticate()
        enqueue(horario)
        val h = api.criarHorario(10, HorarioRequest("SEGUNDA", "09:00", "18:00")).execute().body()!!
        assertEquals(1L, h.id)
        assertEquals("SEGUNDA", h.diaSemana)
        assertEquals("09:00", h.horaInicio)
        assertEquals("18:00", h.horaFim)
        assertEquals(true, h.ativo)
        request("POST", "/api/empresas/10/horarios")
        enqueue("[$horario]")
        assertEquals(listOf(h), api.listarHorariosEmpresa(10).execute().body())
        request("GET", "/api/empresas/10/horarios")
        enqueue("[\"10:00\",\"11:00\"]")
        assertEquals(
            listOf("10:00", "11:00"),
            api.listarHorariosDisponiveis(10, 101, "2030-01-15").execute().body(),
        )
        request("GET", "/api/empresas/10/horarios/disponiveis?servicoId=101&data=2030-01-15")
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(api.removerHorario(1).execute().isSuccessful)
        request("DELETE", "/api/horarios/1")
    }

    @Test(timeout = 15000)
    fun ITH005_reservaETransicoesSaoRequisicoesReais() {
        authenticate()
        enqueue(reserva)
        val a =
            api.criarAgendamento(AgendamentoRequest(10, 101, "2030-01-15", "10:00", "Teste"))
                .execute()
                .body()!!
        assertEquals(30L, a.id)
        assertEquals("Cliente A", a.nomeCliente)
        assertEquals(10L, a.empresaId)
        assertEquals("Estética A", a.empresaNome)
        assertEquals(101L, a.servicoId)
        assertEquals("Lavagem", a.servicoNome)
        assertEquals("2030-01-15", a.data)
        assertEquals("10:00", a.hora)
        assertEquals("PENDENTE", a.status)
        assertEquals("Teste", a.observacao)
        request("POST", "/api/agendamentos")
        enqueue("[$reserva]")
        assertEquals(listOf(a), api.listarAgendamentosEmpresa(10).execute().body())
        request("GET", "/api/empresas/10/agendamentos")
        for ((path, call) in
            listOf(
                "confirmar" to { api.confirmarAgendamento(30) },
                "recusar" to { api.recusarAgendamento(30) },
                "concluir" to { api.concluirAgendamento(30) },
                "cancelar" to { api.cancelarAgendamento(30) },
            )) {
            enqueue(reserva)
            assertTrue(call().execute().isSuccessful)
            request("PUT", "/api/agendamentos/30/$path")
        }
    }

    @Test(timeout = 15000)
    fun ITH006_favoritosETokenVazioMantemContrato() {
        values["token"] = ""
        enqueue("[$empresa]")
        assertEquals(10L, api.listarFavoritos().execute().body()!!.single().id)
        assertNull(request("GET", "/api/favoritos/me").getHeader("Authorization"))
        authenticate()
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(api.favoritarEmpresa(10).execute().isSuccessful)
        request("POST", "/api/favoritos/10")
        server.enqueue(MockResponse().setResponseCode(204))
        assertTrue(api.removerFavorito(10).execute().isSuccessful)
        request("DELETE", "/api/favoritos/10")
        session.salvarUsuario(Usuario(1, "", "a@example.test", "senha", "CLIENTE"))
        assertEquals("A", session.nomeAtual())
        assertEquals("a@example.test", session.emailAtual())
        session.salvarRole(UserRole.EMPRESA)
        assertEquals(UserRole.EMPRESA, session.roleAtual())
        enqueue("[]")
        api.listarFavoritos().execute()
        assertEquals(
            "Bearer token-exclusivo-de-teste",
            request("GET", "/api/favoritos/me").getHeader("Authorization"),
        )
    }

    @Test(timeout = 15000)
    fun ITH007_corposHttpMantemCamposEOpcionaisDosDtos() {
        val gson = com.google.gson.Gson()
        api = RetrofitClient.api(context, server.url("/api/").toString())
        val usuario = Usuario(nome = "Cliente B", email = "b@example.test", senha = "senha-teste")
        assertNull(usuario.id)
        session.salvarUsuario(usuario)
        val auth = AuthResponse("token-b", 2, usuario.nome, usuario.email, usuario.role)
        enqueue(gson.toJson(auth))
        val login = LoginRequest(usuario.email, usuario.senha)
        assertEquals(auth, api.login(login).execute().body())
        val decodedLogin =
            gson.fromJson(
                request("POST", "/api/auth/login").body.readUtf8(),
                LoginRequest::class.java,
            )
        assertEquals(login.email, decodedLogin.email)
        assertEquals(login.senha, decodedLogin.senha)
        val reg = RegisterRequest(usuario.nome, usuario.email, usuario.senha)
        enqueue(gson.toJson(auth))
        api.cadastrarCliente(reg).execute()
        val decoded =
            gson.fromJson(
                request("POST", "/api/auth/register/cliente").body.readUtf8(),
                RegisterRequest::class.java,
            )
        assertEquals(reg.nome, decoded.nome)
        assertEquals(reg.email, decoded.email)
        assertEquals(reg.senha, decoded.senha)
        assertNull(decoded.telefone)
        assertNull(decoded.nomeFantasia)
        val emp = EmpresaRequest(descricao = "Atualizado")
        val expectedEmpresa = EmpresaResponse(10, "Estética A")
        enqueue(gson.toJson(expectedEmpresa))
        assertEquals(expectedEmpresa, api.atualizarEmpresa(10, emp).execute().body())
        val ep =
            gson.fromJson(
                request("PUT", "/api/empresas/10").body.readUtf8(),
                EmpresaRequest::class.java,
            )
        assertEquals(emp.descricao, ep.descricao)
        assertNull(ep.nomeFantasia)
        assertNull(ep.telefone)
        assertNull(ep.cnpj)
        assertNull(ep.cep)
        assertNull(ep.rua)
        assertNull(ep.numero)
        assertNull(ep.bairro)
        assertNull(ep.cidade)
        assertNull(ep.estado)
        assertNull(ep.latitude)
        assertNull(ep.longitude)
        assertNull(ep.aberta)
        val sr = ServicoRequest(nome = "Lavagem", preco = 80.5, duracaoMinutos = 60)
        val expectedServico =
            ServicoResponse(id = 101, nome = "Lavagem", preco = 80.5, duracaoMinutos = 60)
        enqueue(gson.toJson(expectedServico))
        assertEquals(expectedServico, api.criarServico(10, sr).execute().body())
        val sd =
            gson.fromJson(
                request("POST", "/api/empresas/10/servicos").body.readUtf8(),
                ServicoRequest::class.java,
            )
        assertEquals(sr.nome, sd.nome)
        assertEquals(sr.descricao, sd.descricao)
        assertEquals(sr.duracaoMinutos, sd.duracaoMinutos)
        assertEquals(sr.ativo, sd.ativo)
        val hr = HorarioRequest("TERCA", "09:00", "12:00")
        val eh = HorarioResponse(1, "TERCA", "09:00", "12:00")
        enqueue(gson.toJson(eh))
        assertEquals(eh, api.criarHorario(10, hr).execute().body())
        val hd =
            gson.fromJson(
                request("POST", "/api/empresas/10/horarios").body.readUtf8(),
                HorarioRequest::class.java,
            )
        assertEquals(hr.diaSemana, hd.diaSemana)
        assertEquals(hr.horaInicio, hd.horaInicio)
        assertEquals(hr.horaFim, hd.horaFim)
        val ar = AgendamentoRequest(10, 101, "2030-01-15", "10:00")
        val ea =
            AgendamentoResponse(
                30,
                "Cliente B",
                10,
                "Estética A",
                101,
                "Lavagem",
                "2030-01-15",
                "10:00",
                "PENDENTE",
            )
        enqueue(gson.toJson(ea))
        assertEquals(ea, api.criarAgendamento(ar).execute().body())
        val ad =
            gson.fromJson(
                request("POST", "/api/agendamentos").body.readUtf8(),
                AgendamentoRequest::class.java,
            )
        assertEquals(ar.empresaId, ad.empresaId)
        assertEquals(ar.servicoId, ad.servicoId)
        assertEquals(ar.data, ad.data)
        assertEquals(ar.hora, ad.hora)
        assertNull(ad.observacao)
    }

    @Test(timeout = 15000)
    fun ITH008_respostasHttpPreservamTodosOsCamposDoContrato() {
        val gson = com.google.gson.Gson()
        val e =
            EmpresaResponse(
                10,
                "Estética A",
                "Teste",
                "1100000000",
                "Rua A, 1",
                "Centro",
                -23.6,
                -46.7,
                5.0,
                true,
                1.2,
            )
        enqueue(empresa)
        assertEquals(e, api.buscarEmpresa(10).execute().body())
        request("GET", "/api/empresas/10")
        val s = ServicoResponse(101, "Lavagem", "Completa", 80.5, 60, true)
        enqueue("[$servico]")
        assertEquals(listOf(s), api.listarServicosEmpresa(10).execute().body())
        request("GET", "/api/empresas/10/servicos")
        val h = HorarioResponse(1, "SEGUNDA", "09:00", "18:00", true)
        enqueue("[$horario]")
        assertEquals(listOf(h), api.listarHorariosEmpresa(10).execute().body())
        request("GET", "/api/empresas/10/horarios")
        val a =
            AgendamentoResponse(
                30,
                "Cliente A",
                10,
                "Estética A",
                101,
                "Lavagem",
                "2030-01-15",
                "10:00",
                "PENDENTE",
                "Teste",
            )
        enqueue("[$reserva]")
        assertEquals(listOf(a), api.listarMeusAgendamentos().execute().body())
        request("GET", "/api/agendamentos/me")
    }

    @Test(timeout = 15000)
    fun ITH009_sessaoLegadaENomeCompletoMantemTokenNaRequisicao() {
        authenticate()
        session.salvarUsuario(Usuario(1, "Cliente A", "a@example.test", "senha", "CLIENTE"))
        assertEquals("Cliente A", session.nomeAtual())
        assertEquals("a@example.test", session.emailAtual())
        values["role"] = "PAPEL_REMOVIDO"
        assertEquals(UserRole.CLIENTE, session.roleAtual())
        enqueue("[]")
        assertEquals(emptyList<EmpresaResponse>(), api.listarFavoritos().execute().body())
        assertEquals(
            "Bearer token-exclusivo-de-teste",
            request("GET", "/api/favoritos/me").getHeader("Authorization"),
        )
    }

    @Test(timeout = 15000)
    fun ITH010_emailLegadoComMaiusculasPreservaApresentacaoESessao() {
        session.salvarAuth(
            AuthResponse("token-maiusculas", 3, "", "CLIENTE@example.test", "CLIENTE")
        )
        session.salvarUsuario(Usuario(3, "", "CLIENTE@example.test", "senha", "CLIENTE"))
        assertEquals("CLIENTE", session.nomeAtual())
        assertEquals("CLIENTE@example.test", session.emailAtual())
        enqueue("[]")
        assertTrue(api.listarFavoritos().execute().isSuccessful)
        assertEquals(
            "Bearer token-maiusculas",
            request("GET", "/api/favoritos/me").getHeader("Authorization"),
        )
    }

    @Test(timeout = 15000)
    fun ITH012_authMeEnviaTokenELerPerfilNaoApagaCredencial() {
        authenticate()
        enqueue(
            """{"token":"","id":1,"nome":"Cliente A","email":"a@example.test","role":"CLIENTE"}"""
        )
        val response = api.minhaConta().execute()
        assertTrue(response.isSuccessful)
        assertEquals("a@example.test", response.body()!!.email)
        assertEquals("", response.body()!!.token)
        assertEquals(
            "Bearer token-exclusivo-de-teste",
            request("GET", "/api/auth/me").getHeader("Authorization"),
        )
        assertEquals("token-exclusivo-de-teste", session.tokenAtual())
    }

    @Test(timeout = 15000)
    fun ITH013_authMeRecusadoNaoProduzPerfilValido() {
        authenticate()
        for (code in listOf(401, 403)) {
            enqueue("""{"erro":"Sessão recusada de teste"}""", code)
            val response = api.minhaConta().execute()
            assertEquals(code, response.code())
            assertFalse(response.isSuccessful)
            assertNull(response.body())
            assertEquals(
                "Bearer token-exclusivo-de-teste",
                request("GET", "/api/auth/me").getHeader("Authorization"),
            )
        }
    }

    @Test(timeout = 15000)
    fun ITH014_camposOpcionaisOmitidosMantemPadroesNaIntegracaoReal() {
        enqueue("""[{"id":101,"nome":"Lavagem","preco":80,"duracaoMinutos":60}]""")
        assertEquals(true, api.listarServicosEmpresa(10).execute().body()!!.single().ativo)
        request("GET", "/api/empresas/10/servicos")
        enqueue("""[{"id":1,"diaSemana":"MONDAY","horaInicio":"09:00","horaFim":"12:00"}]""")
        assertEquals(true, api.listarHorariosEmpresa(10).execute().body()!!.single().ativo)
        request("GET", "/api/empresas/10/horarios")
    }

    @Test(timeout = 15000)
    fun ITH011_perfilLegadoIncompletoNaoApagaTokenDaRequisicao() {
        authenticate()
        session.salvarUsuario(Usuario(nome = "", email = "", senha = ""))
        assertNotNull(session.nomeAtual())
        assertEquals("token-exclusivo-de-teste", session.tokenAtual())
        enqueue("[]")
        assertTrue(api.listarFavoritos().execute().isSuccessful)
        assertEquals(
            "Bearer token-exclusivo-de-teste",
            request("GET", "/api/favoritos/me").getHeader("Authorization"),
        )
    }
}
