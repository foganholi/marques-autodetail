package br.com.marquesautodetail.api.servico.dto;

import java.math.BigDecimal;

/**
 * Contrato de saída de serviços na API. O record define os campos do JSON sem expor diretamente a
 * entidade JPA.
 */
public record ServicoResponse(
    Long id,
    String nome,
    String descricao,
    BigDecimal preco,
    Integer duracaoMinutos,
    Boolean ativo) {}
