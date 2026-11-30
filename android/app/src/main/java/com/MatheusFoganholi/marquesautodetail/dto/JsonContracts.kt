/**
 * Configura o Gson para preservar valores padrão dos DTOs quando um campo não aparece no JSON.
 * Evita perder o estado ativo padrão na desserialização por reflexão.
 */
package com.MatheusFoganholi.marquesautodetail.dto

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.InstanceCreator

/**
 * Mantém os valores padrão Kotlin quando uma resposta omite campos opcionais. Campos efetivamente
 * presentes no JSON, inclusive null, continuam preservados. IDs zero e nomes vazios são sentinelas
 * de construção, não autenticação válida.
 */
object JsonContracts {
    fun create(): Gson =
        GsonBuilder()
            .registerTypeAdapter(
                EmpresaResponse::class.java,
                InstanceCreator<EmpresaResponse> { EmpresaResponse(0, "") },
            )
            .registerTypeAdapter(
                ServicoResponse::class.java,
                InstanceCreator<ServicoResponse> {
                    ServicoResponse(0, "", preco = 0.0, duracaoMinutos = 0)
                },
            )
            .registerTypeAdapter(
                HorarioResponse::class.java,
                InstanceCreator<HorarioResponse> { HorarioResponse(0, "", "", "") },
            )
            .registerTypeAdapter(
                AgendamentoResponse::class.java,
                InstanceCreator<AgendamentoResponse> {
                    AgendamentoResponse(0, "", 0, "", 0, "", "", "", "")
                },
            )
            .registerTypeAdapter(
                AuthResponse::class.java,
                InstanceCreator<AuthResponse> { AuthResponse("", 0, "", "", "") },
            )
            .create()
}
