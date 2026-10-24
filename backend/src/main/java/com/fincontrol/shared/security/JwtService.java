package com.fincontrol.shared.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/** Emissao e validacao dos access tokens (JWT HS256). */
@Service
public class JwtService {

  private static final String ISSUER = "fincontrol";

  private final SecretKey key;
  private final SecurityProperties properties;
  private final Clock clock;

  public JwtService(SecurityProperties properties, Clock clock) {
    this.properties = properties;
    this.clock = clock;
    byte[] bytes = Decoders.BASE64.decode(properties.jwt().secret());
    if (bytes.length < 32) {
      throw new IllegalStateException("JWT_SECRET deve ter pelo menos 256 bits (base64)");
    }
    this.key = Keys.hmacShaKeyFor(bytes);
  }

  public String generateAccessToken(AuthenticatedUser user) {
    Instant now = clock.instant();
    return Jwts.builder()
        .issuer(ISSUER)
        .subject(user.id().toString())
        .claim("email", user.email())
        .claim("name", user.name())
        .claim("admin", user.admin())
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plus(properties.jwt().accessTokenTtl())))
        .signWith(key)
        .compact();
  }

  public long accessTokenTtlSeconds() {
    return properties.jwt().accessTokenTtl().toSeconds();
  }

  public Optional<AuthenticatedUser> parse(String token) {
    try {
      Claims claims =
          Jwts.parser()
              .verifyWith(key)
              .requireIssuer(ISSUER)
              .clock(() -> Date.from(clock.instant()))
              .build()
              .parseSignedClaims(token)
              .getPayload();
      return Optional.of(
          new AuthenticatedUser(
              UUID.fromString(claims.getSubject()),
              claims.get("email", String.class),
              claims.get("name", String.class),
              Boolean.TRUE.equals(claims.get("admin", Boolean.class))));
    } catch (JwtException | IllegalArgumentException e) {
      return Optional.empty();
    }
  }
}
