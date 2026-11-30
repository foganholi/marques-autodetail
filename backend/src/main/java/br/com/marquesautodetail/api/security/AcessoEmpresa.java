package br.com.marquesautodetail.api.security;

import br.com.marquesautodetail.api.empresa.Empresa;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Centraliza a verificação de propriedade dos recursos da empresa e lança AccessDeniedException
 * quando o usuário não é o dono.
 */
public final class AcessoEmpresa {
  private AcessoEmpresa() {}

  public static void exigirProprietario(Empresa empresa) {
    var auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null
        || !auth.isAuthenticated()
        || empresa == null
        || empresa.getUsuario() == null
        || empresa.getUsuario().getEmail() == null
        || !empresa.getUsuario().getEmail().equals(auth.getName())) {
      throw new AccessDeniedException("Somente o proprietário pode alterar este recurso");
    }
  }
}
