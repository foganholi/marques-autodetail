package br.com.marquesautodetail.api.avaliacao.dto;

import java.time.LocalDateTime;

/**
 * Contrato de saída de avaliações na API. O record define os campos do JSON sem expor diretamente a
 * entidade JPA.
 */
public record AvaliacaoResponse(
    Long id,
    String clienteNome,
    Long empresaId,
    Integer nota,
    String comentario,
    LocalDateTime criadoEm) {}
