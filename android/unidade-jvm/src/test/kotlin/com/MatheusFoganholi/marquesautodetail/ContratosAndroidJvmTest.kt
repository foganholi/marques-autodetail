/**
 * Testes JVM dos modelos, mapeadores e contratos JSON compartilhados com o app. Não abre tela
 * Android nem faz chamadas reais de rede.
 */
package com.MatheusFoganholi.marquesautodetail

import com.MatheusFoganholi.marquesautodetail.domain.RegraEnvioAgendamento
import com.MatheusFoganholi.marquesautodetail.domain.SituacaoEnvio
import com.MatheusFoganholi.marquesautodetail.dto.*
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.IOException
import java.net.SocketTimeoutException
import org.junit.Assert.*
import org.junit.Test

/**
 * Contratos de dados e regras locais executados na JVM. Não são jornadas E2E. Os vetores verificam
 * o formato de envio e os mapeamentos do cliente Android. A validação e a persistência do servidor
 * pertencem aos testes de integração/E2E. Não há rede, banco, Activity ou preparação de dados pelo
 * servidor nesta classe.
 */
class ContratosAndroidJvmTest {
    private val gson = JsonContracts.create()

    private fun wire(expected: String, actual: Any) {
        assertEquals(JsonParser.parseString(expected), gson.toJsonTree(actual))
    }

    @Test
    fun EXU001_autenticacao_preserva_contrato_json_cliente_e_empresa() {
        wire(
            """{"email":"cliente@example.test","senha":"senha-local"}""",
            LoginRequest("cliente@example.test", "senha-local"),
        )
        wire(
            """{"nome":"Empresa de teste","email":"empresa@example.test","senha":"senha-local","telefone":"11999990000","nomeFantasia":"Estética de teste"}""",
            RegisterRequest(
                "Empresa de teste",
                "empresa@example.test",
                "senha-local",
                "11999990000",
                "Estética de teste",
            ),
        )
        val cliente = RegisterRequest("Cliente", "cliente@example.test", "senha-local")
        assertFalse(gson.toJsonTree(cliente).asJsonObject.has("nomeFantasia"))
        val resposta =
            AuthResponse(
                "token-de-teste",
                7L,
                "Empresa de teste",
                "empresa@example.test",
                "EMPRESA",
                11L,
            )
        wire(
            """{"token":"token-de-teste","id":7,"nome":"Empresa de teste","email":"empresa@example.test","role":"EMPRESA","empresaId":11}""",
            resposta,
        )
        val semEmpresa =
            AuthResponse("token-de-teste", 8L, "Cliente", "cliente@example.test", "CLIENTE")
        assertFalse(gson.toJsonTree(semEmpresa).asJsonObject.has("empresaId"))
    }

    @Test
    fun EXU002_catalogo_preserva_preco_duracao_e_desativacao_no_modelo() {
        wire(
            """{"nome":"Polimento","descricao":"Serviço de teste","preco":150.5,"duracaoMinutos":45,"ativo":false}""",
            ServicoRequest("Polimento", "Serviço de teste", 150.5, 45, false),
        )
        val item = ServicoResponse(31L, "Polimento", "Serviço de teste", 150.5, 45, false).toModel()
        assertEquals(31, item.id)
        assertEquals("Polimento", item.nome)
        assertEquals(150.5, item.preco, 0.000001)
        assertEquals(45, item.duracaoMinutos)
        assertFalse(item.ativo)
        val semDescricao =
            ServicoResponse(32L, "Lavagem", preco = 80.0, duracaoMinutos = 60, ativo = null)
                .toModel()
        assertEquals("", semDescricao.descricao)
        assertTrue(semDescricao.ativo)
        wire(
            """{"nome":"Lavagem","preco":80.0,"duracaoMinutos":60,"ativo":true}""",
            ServicoRequest("Lavagem", preco = 80.0, duracaoMinutos = 60),
        )
    }

    @Test
    fun EXU003_perfil_e_catalogo_preservam_endereco_coordenadas_e_estado() {
        val pedido =
            EmpresaRequest(
                "Estética",
                "Descrição",
                "11999990000",
                "cnpj-teste",
                "04824170",
                "Rua de teste",
                "10",
                "Bairro",
                "São Paulo",
                "SP",
                -23.55,
                -46.63,
                true,
            )
        wire(
            """{"nomeFantasia":"Estética","descricao":"Descrição","telefone":"11999990000","cnpj":"cnpj-teste","cep":"04824170","rua":"Rua de teste","numero":"10","bairro":"Bairro","cidade":"São Paulo","estado":"SP","latitude":-23.55,"longitude":-46.63,"aberta":true}""",
            pedido,
        )
        val servico =
            ServicoResponse(31L, "Polimento", preco = 150.5, duracaoMinutos = 45).toModel()
        val empresa =
            EmpresaResponse(
                    11L,
                    "Estética",
                    "Descrição",
                    "11999990000",
                    "Rua de teste, 10",
                    "Bairro",
                    -23.55,
                    -46.63,
                    4.5,
                    true,
                    2.3,
                )
                .toModel(listOf(servico))
        assertEquals("Rua de teste, 10", empresa.endereco)
        assertEquals(-23.55, empresa.latitude, 0.000001)
        assertEquals(-46.63, empresa.longitude, 0.000001)
        assertEquals(4.5, empresa.avaliacao, 0.000001)
        assertEquals("Aberta agora", empresa.tempoMedio)
        assertEquals(31, empresa.servicos.single().id)
        val incompleta = EmpresaResponse(12L, "Sem dados opcionais").toModel()
        assertEquals("Endereço não informado", incompleta.endereco)
        assertEquals("Fechada", incompleta.tempoMedio)
        assertEquals(0.0, incompleta.distanciaKm, 0.0)
        assertTrue(incompleta.servicos.isEmpty())
        assertEquals(0, gson.toJsonTree(EmpresaRequest()).asJsonObject.size())
    }

    @Test
    fun EXU004_agenda_preserva_dia_e_formato_sem_converter_fuso() {
        wire(
            """{"diaSemana":"MONDAY","horaInicio":"09:00","horaFim":"12:00"}""",
            HorarioRequest("MONDAY", "09:00", "12:00"),
        )
        wire(
            """{"id":41,"diaSemana":"MONDAY","horaInicio":"09:00:00","horaFim":"12:00:00","ativo":false}""",
            HorarioResponse(41L, "MONDAY", "09:00:00", "12:00:00", false),
        )
        wire(
            """{"id":42,"diaSemana":"TUESDAY","horaInicio":"09:00","horaFim":"12:00","ativo":true}""",
            HorarioResponse(42L, "TUESDAY", "09:00", "12:00"),
        )
        wire(
            """{"empresaId":11,"servicoId":31,"data":"2026-11-29","hora":"09:00","observacao":"Observação de teste"}""",
            AgendamentoRequest(11L, 31L, "2026-11-29", "09:00", "Observação de teste"),
        )
        assertFalse(
            gson
                .toJsonTree(AgendamentoRequest(11L, 31L, "2026-11-29", "09:00"))
                .asJsonObject
                .has("observacao")
        )
    }

    @Test
    fun EXU005_recebimento_pela_api_nao_equivale_a_confirmacao_comercial() {
        val resposta =
            AgendamentoResponse(
                51L,
                "Cliente",
                11L,
                "Estética",
                31L,
                "Polimento",
                "2026-11-29",
                "09:00:00",
                "PENDENTE",
                "Observação de teste",
            )
        val tela = resposta.toModel()
        assertEquals(51, tela.id)
        assertEquals(11, tela.empresaId)
        assertEquals("2026-11-29", tela.data)
        assertEquals("09:00:00", tela.hora)
        assertEquals("PENDENTE", tela.status)
        val resultado = RegraEnvioAgendamento.recebidoDaApi(resposta)
        assertTrue(resultado.reconhecidoPelaApi)
        assertEquals(SituacaoEnvio.ENVIADO_API, resultado.situacao)
        assertEquals("PENDENTE", resultado.statusRegistro)
        assertNotEquals("CONFIRMADO", resultado.statusRegistro)
        wire(
            """{"empresaId":11,"agendamentoId":51,"nota":5,"comentario":"Atendimento de teste"}""",
            AvaliacaoRequest(11L, 51L, 5, "Atendimento de teste"),
        )
    }

    @Test
    fun EXU006_timeout_e_falha_de_rede_preservam_registro_nao_confirmado() {
        val timeout =
            RegraEnvioAgendamento.falhaRede(SocketTimeoutException("tempo limite de teste"))
        val falha = RegraEnvioAgendamento.falhaRede(IOException("conexão interrompida de teste"))
        val local = RegraEnvioAgendamento.salvoLocal()
        for (resultado in listOf(timeout, falha, local)) {
            assertFalse(resultado.reconhecidoPelaApi)
            assertEquals("LOCAL_NAO_CONFIRMADO", resultado.statusRegistro)
        }
        assertEquals(SituacaoEnvio.ERRO_REDE, timeout.situacao)
        assertEquals(SituacaoEnvio.SOMENTE_LOCAL, local.situacao)
        assertTrue(timeout.mensagem.contains("Tempo de resposta excedido"))
        assertTrue(falha.mensagem.contains("API indisponível"))
        assertTrue(local.mensagem.contains("apenas neste aparelho"))
    }
}
