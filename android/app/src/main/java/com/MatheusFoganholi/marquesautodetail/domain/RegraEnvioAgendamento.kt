/**
 * Distingue resposta da API, falha de rede e salvamento apenas local. Mantém a separação entre
 * envio recebido e confirmação comercial da reserva.
 */
package com.MatheusFoganholi.marquesautodetail.domain

import com.MatheusFoganholi.marquesautodetail.dto.AgendamentoResponse
import java.net.SocketTimeoutException

enum class SituacaoEnvio {
    ENVIADO_API,
    ERRO_REDE,
    SOMENTE_LOCAL,
}

data class ResultadoEnvioAgendamento(
    val situacao: SituacaoEnvio,
    val statusRegistro: String,
    val mensagem: String,
    // Indica resposta da API, não a confirmação comercial do atendimento pela empresa.
    val reconhecidoPelaApi: Boolean,
)

/** Regras compartilhadas com o callback real da tela de agendamento. */
object RegraEnvioAgendamento {
    fun falhaRede(erro: Throwable): ResultadoEnvioAgendamento =
        ResultadoEnvioAgendamento(
            situacao = SituacaoEnvio.ERRO_REDE,
            statusRegistro = "LOCAL_NAO_CONFIRMADO",
            mensagem =
                if (erro is SocketTimeoutException)
                    "Tempo de resposta excedido. O envio não foi confirmado pela API."
                else "API indisponível. O envio não foi confirmado pela API.",
            reconhecidoPelaApi = false,
        )

    fun salvoLocal(): ResultadoEnvioAgendamento =
        ResultadoEnvioAgendamento(
            situacao = SituacaoEnvio.SOMENTE_LOCAL,
            statusRegistro = "LOCAL_NAO_CONFIRMADO",
            mensagem = "Registro salvo apenas neste aparelho, sem confirmação da API.",
            reconhecidoPelaApi = false,
        )

    fun recebidoDaApi(resposta: AgendamentoResponse): ResultadoEnvioAgendamento =
        ResultadoEnvioAgendamento(
            situacao = SituacaoEnvio.ENVIADO_API,
            statusRegistro = resposta.status,
            mensagem = "Agendamento enviado para a empresa",
            reconhecidoPelaApi = true,
        )
}
