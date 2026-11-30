package br.com.marquesautodetail.api.security;

import br.com.marquesautodetail.api.usuario.Usuario;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Emite e valida tokens JWT assinados. O e-mail identifica o titular; a chave e o prazo de validade
 * são obtidos da configuração da API.
 */
@Service
public class JwtService {
  @Value("${app.jwt.secret}")
  private String secret;

  @Value("${app.jwt.expiration-ms}")
  private long expirationMs;

  private SecretKey key() {
    return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
  }

  public String gerarToken(Usuario u) {
    Date now = new Date();
    return Jwts.builder()
        .subject(u.getEmail())
        .claim("role", u.getRole().name())
        .claim("id", u.getId())
        .issuedAt(now)
        .expiration(new Date(now.getTime() + expirationMs))
        .signWith(key())
        .compact();
  }

  public String getEmail(String token) {
    return Jwts.parser()
        .verifyWith(key())
        .build()
        .parseSignedClaims(token)
        .getPayload()
        .getSubject();
  }
}
