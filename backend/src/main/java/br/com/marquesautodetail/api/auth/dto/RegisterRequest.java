package br.com.marquesautodetail.api.auth.dto;

import jakarta.validation.constraints.*;

/**
 * Contrato de entrada de register na API. O record define os campos do JSON sem expor diretamente a
 * entidade JPA.
 */
public record RegisterRequest(
    @NotBlank String nome,
    @Email String email,
    @NotBlank String senha,
    String telefone,
    String nomeFantasia,
    String cnpj) {
  public RegisterRequest(String nome, String email, String senha, String telefone, String nomeFantasia) {
    this(nome, email, senha, telefone, nomeFantasia, null);
  }
}
