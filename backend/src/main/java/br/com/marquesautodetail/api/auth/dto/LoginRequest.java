package br.com.marquesautodetail.api.auth.dto;

import jakarta.validation.constraints.*;

/**
 * Contrato de entrada de login na API. O record define os campos do JSON sem expor diretamente a
 * entidade JPA.
 */
public record LoginRequest(@Email String email, @NotBlank String senha, String role) {
  // Preserva os clientes anteriores; o aplicativo atualizado sempre envia o perfil selecionado.
  public LoginRequest(String email, String senha) {
    this(email, senha, null);
  }
}
