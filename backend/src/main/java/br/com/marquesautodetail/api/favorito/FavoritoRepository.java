package br.com.marquesautodetail.api.favorito;

import br.com.marquesautodetail.api.empresa.Empresa;
import br.com.marquesautodetail.api.usuario.Usuario;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositório Spring Data JPA de favoritos. As consultas declaradas aqui são executadas sobre o
 * PostgreSQL; a autorização e as regras de negócio ficam no serviço.
 */
public interface FavoritoRepository extends JpaRepository<Favorito, Long> {
  List<Favorito> findByCliente(Usuario cliente);

  Optional<Favorito> findByClienteAndEmpresa(Usuario cliente, Empresa empresa);

  void deleteByClienteAndEmpresa(Usuario cliente, Empresa empresa);
}
