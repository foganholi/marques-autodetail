/**
 * Regressões da desserialização Gson para campos omitidos, campos nulos e valores explícitos,
 * usando a configuração real JsonContracts.
 */
package com.MatheusFoganholi.marquesautodetail

import com.MatheusFoganholi.marquesautodetail.dto.*
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class PadroesJsonTest {
    private val gson = JsonContracts.create()

    @Test
    fun EXU007_campo_ativo_omitido_preserva_padrao_do_contrato() {
        val servico =
            gson.fromJson(
                """{"id":31,"nome":"Lavagem","preco":80,"duracaoMinutos":60}""",
                ServicoResponse::class.java,
            )
        val horario =
            gson.fromJson(
                """{"id":41,"diaSemana":"MONDAY","horaInicio":"09:00","horaFim":"12:00"}""",
                HorarioResponse::class.java,
            )
        assertEquals("Ativo ausente deve usar o padrão declarado no DTO", true, servico.ativo)
        assertEquals(true, horario.ativo)
    }

    @Test
    fun EXU008_campo_ativo_explicito_nao_e_substituido_por_padrao() {
        val inativo =
            gson.fromJson(
                """{"id":31,"nome":"Lavagem","preco":80,"duracaoMinutos":60,"ativo":false}""",
                ServicoResponse::class.java,
            )
        val nulo =
            gson.fromJson(
                """{"id":41,"diaSemana":"MONDAY","horaInicio":"09:00","horaFim":"12:00","ativo":null}""",
                HorarioResponse::class.java,
            )
        assertEquals(false, inativo.ativo)
        assertNull(nulo.ativo)
    }

    @Test
    fun EXU009_respostas_reais_preservam_identificadores_e_opcionais() {
        val empresa =
            gson.fromJson(
                """{"id":11,"nomeFantasia":"Estética","aberta":false}""",
                EmpresaResponse::class.java,
            )
        assertEquals(11L, empresa.id)
        assertEquals("Estética", empresa.nomeFantasia)
        assertEquals(false, empresa.aberta)
        assertNull(empresa.endereco)
        val auth =
            gson.fromJson(
                """{"token":"token-local","id":7,"nome":"Cliente","email":"c@example.test","role":"CLIENTE"}""",
                AuthResponse::class.java,
            )
        assertEquals(7L, auth.id)
        assertEquals("CLIENTE", auth.role)
        assertNull(auth.empresaId)
        val reserva =
            gson.fromJson(
                """{"id":51,"nomeCliente":"Cliente","empresaId":11,"empresaNome":"Estética","servicoId":31,"servicoNome":"Lavagem","data":"2026-11-29","hora":"09:00","status":"PENDENTE"}""",
                AgendamentoResponse::class.java,
            )
        assertEquals(51L, reserva.id)
        assertEquals("PENDENTE", reserva.status)
        assertNull(reserva.observacao)
    }
}
