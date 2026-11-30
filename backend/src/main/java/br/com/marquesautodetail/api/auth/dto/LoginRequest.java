package br.com.marquesautodetail.api.auth.dto;

import jakarta.validation.constraints.*;

/**
 * Contrato de entrada de login na API. O record define os campos do JSON sem expor diretamente a
 * entidade JPA.
 */
public record LoginRequest(@Email String email, @NotBlank String senha) {}
