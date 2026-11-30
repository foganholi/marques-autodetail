package br.com.marquesautodetail.api.auth.dto;

/**
 * Contrato de saída de autenticação e cadastro na API. O record define os campos do JSON sem expor
 * diretamente a entidade JPA.
 */
public record AuthResponse(
    String token, Long id, String nome, String email, String role, Long empresaId) {}
