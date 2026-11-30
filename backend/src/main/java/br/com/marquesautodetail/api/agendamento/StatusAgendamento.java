package br.com.marquesautodetail.api.agendamento;

/**
 * Estados usados na reserva: pendente, confirmado, recusado, concluído ou cancelado. Receber a
 * reserva na API não significa confirmação comercial.
 */
public enum StatusAgendamento {
  PENDENTE,
  CONFIRMADO,
  RECUSADO,
  CANCELADO,
  CONCLUIDO
}
