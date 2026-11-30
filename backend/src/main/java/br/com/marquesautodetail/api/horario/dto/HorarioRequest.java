package br.com.marquesautodetail.api.horario.dto;

import java.time.*;

/**
 * Contrato de entrada de expedientes na API. O record define os campos do JSON sem expor
 * diretamente a entidade JPA.
 */
public record HorarioRequest(DayOfWeek diaSemana, LocalTime horaInicio, LocalTime horaFim) {}
