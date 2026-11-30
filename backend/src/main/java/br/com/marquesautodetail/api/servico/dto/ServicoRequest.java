package br.com.marquesautodetail.api.servico.dto;

import java.math.BigDecimal;

/**
 * Contrato de entrada de serviços na API. O record define os campos do JSON sem expor diretamente a
 * entidade JPA.
 */
public record ServicoRequest(
    String nome, String descricao, BigDecimal preco, Integer duracaoMinutos) {}
