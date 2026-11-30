/** Modelo visual do serviço, com preço e duração usados no catálogo e no formulário de reserva. */
package com.MatheusFoganholi.marquesautodetail.model

data class Servico(
    val id: Int,
    val nome: String,
    val descricao: String,
    val preco: Double,
    val duracaoMinutos: Int,
    val ativo: Boolean = true,
)
