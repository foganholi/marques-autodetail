package br.com.marquesautodetail.api.horario.dto;

import java.time.*;

/**
 * Contrato de saída de expedientes na API. O record define os campos do JSON sem expor diretamente
 * a entidade JPA.
 */
public record HorarioResponse(
    Long id, DayOfWeek diaSemana, LocalTime horaInicio, LocalTime horaFim, Boolean ativo) {}
