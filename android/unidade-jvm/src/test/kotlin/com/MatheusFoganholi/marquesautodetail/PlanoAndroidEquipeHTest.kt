/** Casos unitários Android da matriz original, executados na JVM com dependências controladas. */
package com.MatheusFoganholi.marquesautodetail

import android.content.Context
import android.content.SharedPreferences
import com.MatheusFoganholi.marquesautodetail.domain.RegraEnvioAgendamento
import com.MatheusFoganholi.marquesautodetail.domain.SituacaoEnvio
import com.MatheusFoganholi.marquesautodetail.dto.AgendamentoResponse
import com.MatheusFoganholi.marquesautodetail.dto.ServicoResponse
import com.MatheusFoganholi.marquesautodetail.dto.toModel
import com.MatheusFoganholi.marquesautodetail.util.SessionManager
import java.net.SocketTimeoutException
import org.junit.Assert.*
import org.junit.Test
import org.mockito.ArgumentMatchers.*
import org.mockito.Mockito.*

class PlanoAndroidEquipeHTest {
    @Test
    fun CT063_preservaCamposESituacaoDoServico() {
        val modelo = ServicoResponse(101, "Lavagem", "Completa", 80.50, 60, false).toModel()
        assertEquals(101, modelo.id)
        assertEquals("Lavagem", modelo.nome)
        assertEquals("Completa", modelo.descricao)
        assertEquals(80.50, modelo.preco, 0.000001)
        assertEquals(60, modelo.duracaoMinutos)
        assertFalse("A situação inativa do DTO precisa ser preservada", modelo.ativo)
        assertEquals("", ServicoResponse(102, "Outro", null, 10.0, 30, true).toModel().descricao)
        assertTrue(ServicoResponse(102, "Outro", null, 10.0, 30, true).toModel().ativo)
    }

    @Test
    fun CT064_timeoutProduzEstadoDeErroSemSucesso() {
        val resultado =
            RegraEnvioAgendamento.falhaRede(SocketTimeoutException("tempo excedido de teste"))
        assertEquals(SituacaoEnvio.ERRO_REDE, resultado.situacao)
        assertFalse(resultado.reconhecidoPelaApi)
        assertEquals("LOCAL_NAO_CONFIRMADO", resultado.statusRegistro)
        assertTrue(resultado.mensagem.contains("Tempo de resposta excedido"))
    }

    @Test
    fun CT065_fallbackLocalNaoConfirmaEnvioNaApi() {
        val local = RegraEnvioAgendamento.salvoLocal()
        assertEquals(SituacaoEnvio.SOMENTE_LOCAL, local.situacao)
        assertFalse(local.reconhecidoPelaApi)
        assertEquals("LOCAL_NAO_CONFIRMADO", local.statusRegistro)
        assertTrue(local.mensagem.contains("sem confirmação da API"))
        val remoto =
            RegraEnvioAgendamento.recebidoDaApi(
                AgendamentoResponse(
                    30,
                    "Cliente A",
                    10,
                    "Empresa A",
                    101,
                    "Lavagem",
                    "2030-01-02",
                    "10:00",
                    "PENDENTE",
                )
            )
        assertTrue(remoto.reconhecidoPelaApi)
        assertEquals(SituacaoEnvio.ENVIADO_API, remoto.situacao)
        assertEquals("PENDENTE", remoto.statusRegistro)
    }

    @Test
    fun CT066_limparSolicitaClearApplyERemoveIdentidadeLida() {
        val contexto = mock(Context::class.java)
        val prefs = mock(SharedPreferences::class.java)
        val editor = mock(SharedPreferences.Editor::class.java)
        val dados =
            mutableMapOf<String, Any>(
                "token" to "token-controlado",
                "usuarioId" to 1L,
                "email" to "cliente.a@example.test",
                "role" to "EMPRESA",
                "empresaId" to 10L,
            )
        `when`(contexto.getSharedPreferences("marques_session", Context.MODE_PRIVATE))
            .thenReturn(prefs)
        `when`(prefs.edit()).thenReturn(editor)
        `when`(prefs.getString(anyString(), nullable(String::class.java))).thenAnswer {
            dados[it.getArgument<String>(0)] as String? ?: it.getArgument<String?>(1)
        }
        `when`(prefs.getLong(anyString(), anyLong())).thenAnswer {
            dados[it.getArgument<String>(0)] as Long? ?: it.getArgument<Long>(1)
        }
        `when`(editor.clear()).thenAnswer {
            dados.clear()
            editor
        }
        val sessao = SessionManager(contexto)
        assertEquals("token-controlado", sessao.tokenAtual())
        assertEquals(1L, sessao.usuarioIdAtual())
        sessao.limpar()
        verify(editor).clear()
        verify(editor).apply()
        assertNull(sessao.tokenAtual())
        assertEquals(-1L, sessao.usuarioIdAtual())
        assertNull(sessao.empresaIdAtual())
        assertTrue(dados.isEmpty())
    }
}
