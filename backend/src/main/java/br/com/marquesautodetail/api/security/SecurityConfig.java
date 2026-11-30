package br.com.marquesautodetail.api.security;

import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Configura uma API sem sessão HTTP, autenticação por JWT e senhas BCrypt. Define quais consultas
 * são públicas e quais operações exigem autenticação.
 */
@Configuration
public class SecurityConfig {
  private final JwtAuthFilter filter;

  public SecurityConfig(JwtAuthFilter filter) {
    this.filter = filter;
  }

  @Bean
  SecurityFilterChain chain(HttpSecurity http) throws Exception {
    return http.csrf(c -> c.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint(
                        (request, response, error) -> {
                          response.setStatus(401);
                          response.setContentType("application/json;charset=UTF-8");
                          response.getWriter().write("{\"erro\":\"Autenticação necessária\"}");
                        })
                    .accessDeniedHandler(
                        (request, response, error) -> {
                          response.setStatus(403);
                          response.setContentType("application/json;charset=UTF-8");
                          response.getWriter().write("{\"erro\":\"Acesso não autorizado\"}");
                        }))
        .authorizeHttpRequests(
            a ->
                a.requestMatchers("/auth/login", "/auth/register/**")
                    .permitAll()
                    .requestMatchers("/auth/me")
                    .authenticated()
                    .requestMatchers(HttpMethod.GET, "/empresas/*/agendamentos")
                    .authenticated()
                    .requestMatchers(HttpMethod.GET, "/empresas/**")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/servicos/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class)
        .build();
  }

  @Bean
  PasswordEncoder encoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  AuthenticationManager authenticationManager(AuthenticationConfiguration c) throws Exception {
    return c.getAuthenticationManager();
  }
}
