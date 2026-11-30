package br.com.marquesautodetail.api.usuario;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório Spring Data JPA de usuários. As consultas declaradas aqui são executadas sobre o
 * PostgreSQL; a autorização e as regras de negócio ficam no serviço.
 */
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
  Optional<Usuario> findByEmail(String email);

  boolean existsByEmail(String email);
}
