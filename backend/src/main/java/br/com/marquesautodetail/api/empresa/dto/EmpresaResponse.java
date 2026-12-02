package br.com.marquesautodetail.api.empresa.dto;

/**
 * Contrato de saída de empresas na API. O record define os campos do JSON sem expor diretamente a
 * entidade JPA.
 */
public record EmpresaResponse(
    Long id,
    String nomeFantasia,
    String descricao,
    String telefone,
    String endereco,
    String bairro,
    Double latitude,
    Double longitude,
    Double mediaAvaliacao,
    Boolean aberta,
    Double distanciaKm,
    String cnpj) {
  public EmpresaResponse(Long id, String nomeFantasia, String descricao, String telefone,
      String endereco, String bairro, Double latitude, Double longitude, Double mediaAvaliacao,
      Boolean aberta, Double distanciaKm) {
    this(id, nomeFantasia, descricao, telefone, endereco, bairro, latitude, longitude,
        mediaAvaliacao, aberta, distanciaKm, null);
  }
}
