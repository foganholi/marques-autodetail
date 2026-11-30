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
    String nomeFantasia) {}
