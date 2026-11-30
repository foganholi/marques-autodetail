package br.com.marquesautodetail.api.usuario;

/**
 * Perfis de autorização: CLIENTE e EMPRESA. As permissões são verificadas no backend, não apenas
 * nas telas.
 */
public enum Role {
  CLIENTE,
  EMPRESA,
  ADMIN
}
