package br.com.marquesautodetail.api.avaliacao.dto;

/**
 * Contrato de entrada de avaliações na API. O record define os campos do JSON sem expor diretamente
 * a entidade JPA.
 */
public record AvaliacaoRequest(
    Long empresaId, Long agendamentoId, Integer nota, String comentario) {}
