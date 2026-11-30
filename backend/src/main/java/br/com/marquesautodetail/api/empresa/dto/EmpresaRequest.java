package br.com.marquesautodetail.api.empresa.dto;

/**
 * Contrato de entrada de empresas na API. O record define os campos do JSON sem expor diretamente a
 * entidade JPA.
 */
public record EmpresaRequest(
    String nomeFantasia,
    String descricao,
    String telefone,
    String cnpj,
    String cep,
    String rua,
    String numero,
    String bairro,
    String cidade,
    String estado,
    Double latitude,
    Double longitude,
    Boolean aberta) {}
