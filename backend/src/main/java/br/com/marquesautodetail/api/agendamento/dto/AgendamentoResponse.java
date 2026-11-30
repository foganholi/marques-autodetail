package br.com.marquesautodetail.api.agendamento.dto;

import java.time.*;

/**
 * Contrato de saída de reservas na API. O record define os campos do JSON sem expor diretamente a
 * entidade JPA.
 */
public record AgendamentoResponse(
    Long id,
    String nomeCliente,
    Long empresaId,
    String empresaNome,
    Long servicoId,
    String servicoNome,
    LocalDate data,
    LocalTime hora,
    String status,
    String observacao) {}
