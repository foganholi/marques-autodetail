package br.com.marquesautodetail.api.agendamento.dto;

import java.time.*;

/**
 * Contrato de entrada de reservas na API. O record define os campos do JSON sem expor diretamente a
 * entidade JPA.
 */
public record AgendamentoRequest(
    Long empresaId, Long servicoId, LocalDate data, LocalTime hora, String observacao) {}
