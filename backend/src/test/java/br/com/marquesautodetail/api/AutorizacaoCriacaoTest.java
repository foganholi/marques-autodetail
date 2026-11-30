package br.com.marquesautodetail.api;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import br.com.marquesautodetail.api.horario.dto.HorarioRequest;
import br.com.marquesautodetail.api.usuario.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;

/** Confere que criar serviços ou expediente exige propriedade, além de estar autenticado. */
class AutorizacaoCriacaoTest {
  PlanoEquipeHTest f;

  @BeforeEach
  void preparar() {
    f = new PlanoEquipeHTest();
    f.preparar();
  }

  @AfterEach
  void limpar() {
    f.limpar();
  }

  private List<Usuario> intrusos() {
    Usuario outroDono = new Usuario();
    outroDono.setEmail("outra.empresa@example.test");
    outroDono.setRole(Role.EMPRESA);
    return List.of(f.cliente, outroDono);
  }

  @Test
  @DisplayName("EX041 - Impedir criação de serviço em empresa de outro usuário")
  void EX041_servico_de_outra_empresa_nao_e_criado() {
    for (Usuario intruso : intrusos()) {
      f.entrar(intruso);
      assertThrows(
          AccessDeniedException.class, () -> f.catalogo.criar(10L, f.novo(BigDecimal.TEN, 60)));
    }
    verify(f.servicos, never()).save(any());
  }

  @Test
  @DisplayName("EX042 - Impedir criação de expediente em empresa de outro usuário")
  void EX042_expediente_de_outra_empresa_nao_e_criado() {
    for (Usuario intruso : intrusos()) {
      f.entrar(intruso);
      assertThrows(
          AccessDeniedException.class,
          () ->
              f.horario.criar(
                  10L, new HorarioRequest(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.NOON)));
    }
    verify(f.faixas, never()).save(any());
  }
}
