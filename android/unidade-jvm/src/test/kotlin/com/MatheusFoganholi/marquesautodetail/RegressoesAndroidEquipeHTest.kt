/**
 * Regressões JVM de sessão, preferências, contratos e regras locais de envio. As respostas
 * simuladas não representam chamadas reais ao backend.
 */
package com.MatheusFoganholi.marquesautodetail

import android.content.Context
import android.content.SharedPreferences
import com.MatheusFoganholi.marquesautodetail.domain.RegraEnvioAgendamento
import com.MatheusFoganholi.marquesautodetail.domain.SituacaoEnvio
import com.MatheusFoganholi.marquesautodetail.dto.*
import com.MatheusFoganholi.marquesautodetail.model.*
import com.MatheusFoganholi.marquesautodetail.util.SessionManager
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test
import org.mockito.ArgumentMatchers.*
import org.mockito.Mockito.*

/** Regressões auxiliares de unidades e conversão JSON em memória. Não executam HTTP. */
class RegressoesAndroidEquipeHTest {
    private val gson = Gson() // Mesma versão 2.10.1 declarada no aplicativo.

    private fun json(value: Any): JsonObject = gson.toJsonTree(value).asJsonObject

    @Test
    fun EXA001_respostaAuthClientePersisteIdentidadeSemEmpresa() {
        val resposta =
            gson.fromJson(
                """{"token":"jwt-teste","id":51,"nome":"Cliente A","email":"a@example.test","role":"CLIENTE"}""",
                AuthResponse::class.java,
            )
        assertEquals(
            AuthResponse("jwt-teste", 51, "Cliente A", "a@example.test", "CLIENTE"),
            resposta,
        )
        val armazenamento = PreferenciasControladas()
        val sessao = SessionManager(armazenamento.contexto)
        sessao.salvarAuth(resposta)
        assertEquals("jwt-teste", sessao.tokenAtual())
        assertEquals(51L, sessao.usuarioIdAtual())
        assertEquals("Cliente A", sessao.nomeAtual())
        assertEquals("a@example.test", sessao.emailAtual())
        assertEquals(UserRole.CLIENTE, sessao.roleAtual())
        assertNull(sessao.empresaIdAtual())
        verify(armazenamento.editor).apply()
    }

    @Test
    fun EXA002_respostaAuthEmpresaERoleAtualizadosAntesDeLimpar() {
        val resposta =
            gson.fromJson(
                """{"token":"jwt-empresa","id":61,"nome":"Empresa A","email":"empresa@example.test","role":"EMPRESA","empresaId":10}""",
                AuthResponse::class.java,
            )
        assertEquals(
            AuthResponse("jwt-empresa", 61, "Empresa A", "empresa@example.test", "EMPRESA", 10),
            resposta,
        )
        val armazenamento = PreferenciasControladas()
        val sessao = SessionManager(armazenamento.contexto)
        sessao.salvarAuth(resposta)
        assertEquals(10L, sessao.empresaIdAtual())
        assertEquals(UserRole.EMPRESA, sessao.roleAtual())
        sessao.salvarRole(UserRole.CLIENTE)
        assertEquals(UserRole.CLIENTE, sessao.roleAtual())
        sessao.limpar()
        assertNull(sessao.tokenAtual())
        assertEquals(-1L, sessao.usuarioIdAtual())
        assertNull(sessao.empresaIdAtual())
        assertEquals(UserRole.CLIENTE, sessao.roleAtual())
        assertTrue(armazenamento.persistidos.isEmpty())
    }

    @Test
    fun EXA003_usuarioLegadoSemNomeUsaPrefixoEmailSemCriarToken() {
        val armazenamento = PreferenciasControladas()
        val usuario =
            gson.fromJson(
                """{"nome":"","email":"matheus@example.test","senha":"teste","role":"EMPRESA"}""",
                Usuario::class.java,
            )
        assertEquals(
            Usuario(nome = "", email = "matheus@example.test", senha = "teste", role = "EMPRESA"),
            usuario,
        )
        assertNull(usuario.id)
        assertEquals("teste", usuario.senha)
        val sessao = SessionManager(armazenamento.contexto)
        sessao.salvarUsuario(usuario)
        assertEquals("Matheus", sessao.nomeAtual())
        assertEquals("matheus@example.test", sessao.emailAtual())
        assertEquals(UserRole.EMPRESA, sessao.roleAtual())
        assertNull(sessao.tokenAtual())
        assertEquals(-1L, sessao.usuarioIdAtual())
    }

    @Test
    fun EXA004_usuarioLegadoComNomePreservaNomeInformado() {
        val armazenamento = PreferenciasControladas()
        val usuario = Usuario(7, "Letícia", "leticia@example.test", "senha-controlada")
        val sessao = SessionManager(armazenamento.contexto)
        sessao.salvarUsuario(usuario)
        assertEquals("Letícia", sessao.nomeAtual())
        assertEquals("leticia@example.test", sessao.emailAtual())
        assertEquals(UserRole.CLIENTE, sessao.roleAtual())
        assertFalse(armazenamento.persistidos.containsKey("senha"))
        assertNull(sessao.tokenAtual())
    }

    @Test
    fun EXA005_sessaoVaziaENulosTemValoresDeExibicaoSeguros() {
        val armazenamento = PreferenciasControladas()
        val sessao = SessionManager(armazenamento.contexto)
        assertNull(sessao.tokenAtual())
        assertEquals(-1L, sessao.usuarioIdAtual())
        assertNull(sessao.empresaIdAtual())
        assertEquals("Usuário", sessao.nomeAtual())
        assertEquals("email@exemplo.com", sessao.emailAtual())
        assertEquals(UserRole.CLIENTE, sessao.roleAtual())
        armazenamento.persistidos["nome"] = null
        armazenamento.persistidos["email"] = null
        armazenamento.persistidos["empresaId"] = 0L
        assertEquals("Usuário", sessao.nomeAtual())
        assertEquals("email@exemplo.com", sessao.emailAtual())
        assertNull(sessao.empresaIdAtual())
    }

    @Test
    fun EXA006_roleRecebidaAceitaCaixaDiferenteERecusaValorDesconhecido() {
        assertEquals(UserRole.EMPRESA, UserRole.from("empresa"))
        assertEquals(UserRole.EMPRESA, UserRole.from("EMPRESA"))
        assertEquals(UserRole.CLIENTE, UserRole.from("cliente"))
        assertEquals(UserRole.CLIENTE, UserRole.from("ADMIN"))
        assertEquals(UserRole.CLIENTE, UserRole.from(""))
        assertEquals(UserRole.CLIENTE, UserRole.from(null))
    }

    @Test
    fun EXA007_empresaDaApiPreservaDadosDoCatalogoNoModelo() {
        val payload =
            """{"id":20,"nomeFantasia":"Estética A","descricao":"Polimento","telefone":"1100000000","endereco":"Rua A, 10","bairro":"Centro","latitude":-23.5,"longitude":-46.6,"mediaAvaliacao":4.5,"aberta":true,"distanciaKm":2.3}"""
        val dto = gson.fromJson(payload, EmpresaResponse::class.java)
        assertEquals(
            EmpresaResponse(
                20,
                "Estética A",
                "Polimento",
                "1100000000",
                "Rua A, 10",
                "Centro",
                -23.5,
                -46.6,
                4.5,
                true,
                2.3,
            ),
            dto,
        )
        assertEquals("1100000000", dto.telefone)
        val servicos = listOf(Servico(101, "Lavagem", "Completa", 80.5, 60, false))
        val modelo = dto.toModel(servicos)
        assertEquals(20, modelo.id)
        assertEquals("Estética A", modelo.nome)
        assertEquals("Rua A, 10", modelo.endereco)
        assertEquals("Centro", modelo.bairro)
        assertEquals(-23.5, modelo.latitude, 0.00001)
        assertEquals(-46.6, modelo.longitude, 0.00001)
        assertEquals(4.5, modelo.avaliacao, 0.00001)
        assertEquals("Aberta agora", modelo.tempoMedio)
        assertEquals("Polimento", modelo.descricao)
        assertSame(servicos, modelo.servicos)
        assertEquals(2.3, modelo.distanciaKm, 0.00001)
        assertFalse(modelo.favorita)
    }

    @Test
    fun EXA008_empresaComOpcionaisAusentesUsaFallbackDeExibicao() {
        val dto = EmpresaResponse(21, "Empresa sem detalhes")
        val modelo = dto.toModel()
        assertEquals("Endereço não informado", modelo.endereco)
        assertEquals("", modelo.bairro)
        assertEquals(0.0, modelo.latitude, 0.0)
        assertEquals(0.0, modelo.longitude, 0.0)
        assertEquals(0.0, modelo.avaliacao, 0.0)
        assertEquals("Fechada", modelo.tempoMedio)
        assertEquals("Empresa cadastrada na plataforma Elite AutoDetail.", modelo.descricao)
        assertTrue(modelo.servicos.isEmpty())
        assertEquals(0.0, modelo.distanciaKm, 0.0)
        assertFalse(modelo.favorita)
        assertEquals("Fechada", dto.copy(aberta = false).toModel().tempoMedio)
    }

    @Test
    fun EXA009_loginECadastroGeramChavesDoContratoHttpSemExecutarRede() {
        val login = LoginRequest("cliente@example.test", "senha-de-teste")
        val wireLogin = json(login)
        assertEquals(setOf("email", "senha"), wireLogin.keySet())
        assertEquals("cliente@example.test", wireLogin["email"].asString)
        assertEquals("senha-de-teste", wireLogin["senha"].asString)
        val decoded = gson.fromJson(wireLogin, LoginRequest::class.java)
        assertEquals(login.email, decoded.email)
        assertEquals(login.senha, decoded.senha)
        val cadastro =
            RegisterRequest(
                "Cliente A",
                "a@example.test",
                "senha-teste",
                "11900000000",
                "Estética A",
            )
        val wire = json(cadastro)
        assertEquals(setOf("nome", "email", "senha", "telefone", "nomeFantasia"), wire.keySet())
        val esperado =
            mapOf(
                "nome" to "Cliente A",
                "email" to "a@example.test",
                "senha" to "senha-teste",
                "telefone" to "11900000000",
                "nomeFantasia" to "Estética A",
            )
        esperado.forEach { (key, value) -> assertEquals(value, wire[key].asString) }
        val back = gson.fromJson(wire, RegisterRequest::class.java)
        assertEquals(cadastro, back)
        assertEquals("Cliente A", back.nome)
        assertEquals("a@example.test", back.email)
        assertEquals("senha-teste", back.senha)
        assertEquals("11900000000", back.telefone)
        assertEquals("Estética A", back.nomeFantasia)
        assertEquals(
            setOf("nome", "email", "senha"),
            json(RegisterRequest("A", "a@example.test", "x")).keySet(),
        )
    }

    @Test
    fun EXA010_alteracaoEmpresaSerializaEnderecoCoordenadasESituacao() {
        val request =
            EmpresaRequest(
                "Estética A",
                "Descrição",
                "1100000000",
                "00000000000100",
                "00000000",
                "Rua A",
                "10",
                "Centro",
                "São Paulo",
                "SP",
                -23.5,
                -46.6,
                false,
            )
        val wire = json(request)
        assertEquals(
            setOf(
                "nomeFantasia",
                "descricao",
                "telefone",
                "cnpj",
                "cep",
                "rua",
                "numero",
                "bairro",
                "cidade",
                "estado",
                "latitude",
                "longitude",
                "aberta",
            ),
            wire.keySet(),
        )
        assertFalse(wire["aberta"].asBoolean)
        assertEquals(-23.5, wire["latitude"].asDouble, 0.0)
        assertEquals(-46.6, wire["longitude"].asDouble, 0.0)
        val decoded = gson.fromJson(wire, EmpresaRequest::class.java)
        assertEquals(request, decoded)
        assertEquals("Estética A", decoded.nomeFantasia)
        assertEquals("Descrição", decoded.descricao)
        assertEquals("1100000000", decoded.telefone)
        assertEquals("00000000000100", decoded.cnpj)
        assertEquals("00000000", decoded.cep)
        assertEquals("Rua A", decoded.rua)
        assertEquals("10", decoded.numero)
        assertEquals("Centro", decoded.bairro)
        assertEquals("São Paulo", decoded.cidade)
        assertEquals("SP", decoded.estado)
        assertEquals(-23.5, decoded.latitude!!, 0.0)
        assertEquals(-46.6, decoded.longitude!!, 0.0)
        assertEquals(false, decoded.aberta)
        assertTrue(
            "Uma atualização vazia não envia valores null",
            json(EmpresaRequest()).keySet().isEmpty(),
        )
    }

    @Test
    fun EXA011_servicoSerializaNumerosEInatividadeSemPerderCampos() {
        val request = ServicoRequest("Polimento", "Técnico", 120.75, 90, false)
        val wire = json(request)
        assertEquals(setOf("nome", "descricao", "preco", "duracaoMinutos", "ativo"), wire.keySet())
        assertEquals(120.75, wire["preco"].asDouble, 0.0)
        assertEquals(90, wire["duracaoMinutos"].asInt)
        assertFalse(wire["ativo"].asBoolean)
        val decoded = gson.fromJson(wire, ServicoRequest::class.java)
        assertEquals(request, decoded)
        assertEquals("Polimento", decoded.nome)
        assertEquals("Técnico", decoded.descricao)
        assertEquals(120.75, decoded.preco, 0.0)
        assertEquals(90, decoded.duracaoMinutos)
        assertEquals(false, decoded.ativo)
        val minimo = ServicoRequest("Lavagem", preco = 80.5, duracaoMinutos = 60)
        assertEquals(true, minimo.ativo)
        assertFalse(json(minimo).has("descricao"))
        val resposta =
            gson.fromJson(
                """{"id":101,"nome":"Polimento","descricao":"Técnico","preco":120.75,"duracaoMinutos":90,"ativo":false}""",
                ServicoResponse::class.java,
            )
        assertEquals(ServicoResponse(101, "Polimento", "Técnico", 120.75, 90, false), resposta)
        assertFalse(resposta.toModel().ativo)
        assertTrue(
            "Campo opcional null usa contrato padrão do mapper",
            ServicoResponse(103, "Outro", null, 10.0, 30, null).toModel().ativo,
        )
    }

    @Test
    fun EXA012_horarioPreservaDiaHorasEExclusaoLogica() {
        val request = HorarioRequest("MONDAY", "09:00", "18:00")
        val wire = json(request)
        assertEquals(setOf("diaSemana", "horaInicio", "horaFim"), wire.keySet())
        assertEquals("MONDAY", wire["diaSemana"].asString)
        assertEquals("09:00", wire["horaInicio"].asString)
        assertEquals("18:00", wire["horaFim"].asString)
        val decoded = gson.fromJson(wire, HorarioRequest::class.java)
        assertEquals(request, decoded)
        assertEquals("MONDAY", decoded.diaSemana)
        assertEquals("09:00", decoded.horaInicio)
        assertEquals("18:00", decoded.horaFim)
        val resposta =
            gson.fromJson(
                """{"id":41,"diaSemana":"MONDAY","horaInicio":"09:00","horaFim":"18:00","ativo":false}""",
                HorarioResponse::class.java,
            )
        assertEquals(HorarioResponse(41, "MONDAY", "09:00", "18:00", false), resposta)
        assertEquals(41L, resposta.id)
        assertEquals("MONDAY", resposta.diaSemana)
        assertEquals("09:00", resposta.horaInicio)
        assertEquals("18:00", resposta.horaFim)
        assertEquals(false, resposta.ativo)
        assertTrue(HorarioResponse(42, "TUESDAY", "09:00", "12:00").ativo == true)
    }

    @Test
    fun EXA013_agendamentoPreservaContratoEDadosMostradosNoHistorico() {
        val request = AgendamentoRequest(10, 101, "2030-01-02", "10:00", "Observação de teste")
        val wire = json(request)
        assertEquals(setOf("empresaId", "servicoId", "data", "hora", "observacao"), wire.keySet())
        assertEquals(10L, wire["empresaId"].asLong)
        assertEquals(101L, wire["servicoId"].asLong)
        assertEquals("2030-01-02", wire["data"].asString)
        assertEquals("10:00", wire["hora"].asString)
        assertEquals("Observação de teste", wire["observacao"].asString)
        val decoded = gson.fromJson(wire, AgendamentoRequest::class.java)
        assertEquals(request, decoded)
        assertEquals(10L, decoded.empresaId)
        assertEquals(101L, decoded.servicoId)
        assertEquals("2030-01-02", decoded.data)
        assertEquals("10:00", decoded.hora)
        assertEquals("Observação de teste", decoded.observacao)
        assertFalse(json(AgendamentoRequest(10, 101, "2030-01-02", "10:00")).has("observacao"))
        val resposta =
            gson.fromJson(
                """{"id":30,"nomeCliente":"Cliente A","empresaId":10,"empresaNome":"Estética A","servicoId":101,"servicoNome":"Lavagem","data":"2030-01-02","hora":"10:00","status":"PENDENTE","observacao":"Teste"}""",
                AgendamentoResponse::class.java,
            )
        assertEquals(
            AgendamentoResponse(
                30,
                "Cliente A",
                10,
                "Estética A",
                101,
                "Lavagem",
                "2030-01-02",
                "10:00",
                "PENDENTE",
                "Teste",
            ),
            resposta,
        )
        assertEquals(101L, resposta.servicoId)
        assertEquals("Teste", resposta.observacao)
        val modelo = resposta.toModel()
        assertEquals(30, modelo.id)
        assertEquals("Cliente A", modelo.nomeCliente)
        assertEquals(10, modelo.empresaId)
        assertEquals("Estética A", modelo.empresaNome)
        assertEquals("Lavagem", modelo.servico)
        assertEquals("2030-01-02", modelo.data)
        assertEquals("10:00", modelo.hora)
        assertEquals("PENDENTE", modelo.status)
    }

    @Test
    fun EXA014_falhaDeConexaoTambemNaoConfirmaReserva() {
        val estado = RegraEnvioAgendamento.falhaRede(IOException("rede indisponível de teste"))
        assertEquals(SituacaoEnvio.ERRO_REDE, estado.situacao)
        assertFalse(estado.reconhecidoPelaApi)
        assertEquals("LOCAL_NAO_CONFIRMADO", estado.statusRegistro)
        assertTrue(estado.mensagem.startsWith("API indisponível"))
    }

    /** Simula os efeitos edit/clear/apply; não substitui a classe SessionManager testada. */
    private class PreferenciasControladas {
        val contexto = mock(Context::class.java)
        val prefs = mock(SharedPreferences::class.java)
        val editor = mock(SharedPreferences.Editor::class.java)
        val persistidos = mutableMapOf<String, Any?>()
        private val pendentes = mutableMapOf<String, Any?>()
        private var apagar = false

        init {
            `when`(contexto.getSharedPreferences("marques_session", Context.MODE_PRIVATE))
                .thenReturn(prefs)
            `when`(prefs.edit()).thenReturn(editor)
            `when`(prefs.getString(anyString(), nullable(String::class.java))).thenAnswer {
                if (persistidos.containsKey(it.getArgument<String>(0)))
                    persistidos[it.getArgument<String>(0)] as String?
                else it.getArgument<String?>(1)
            }
            `when`(prefs.getLong(anyString(), anyLong())).thenAnswer {
                persistidos[it.getArgument<String>(0)] as Long? ?: it.getArgument<Long>(1)
            }
            `when`(editor.putString(anyString(), nullable(String::class.java))).thenAnswer {
                pendentes[it.getArgument<String>(0)] = it.getArgument<String?>(1)
                editor
            }
            `when`(editor.putLong(anyString(), anyLong())).thenAnswer {
                pendentes[it.getArgument<String>(0)] = it.getArgument<Long>(1)
                editor
            }
            `when`(editor.clear()).thenAnswer {
                apagar = true
                pendentes.clear()
                editor
            }
            doAnswer {
                    if (apagar) persistidos.clear()
                    persistidos.putAll(pendentes)
                    pendentes.clear()
                    apagar = false
                    null
                }
                .`when`(editor)
                .apply()
        }
    }
}
