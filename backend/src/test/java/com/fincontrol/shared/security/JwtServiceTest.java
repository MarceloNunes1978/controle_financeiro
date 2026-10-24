package com.fincontrol.shared.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

  private static final String SECRET =
      Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());
  private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");

  private final AuthenticatedUser user =
      new AuthenticatedUser(UUID.randomUUID(), "ana@example.com", "Ana", false);

  private JwtService service(String secret, Clock clock) {
    return new JwtService(
        new SecurityProperties(
            new SecurityProperties.Jwt(secret, Duration.ofMinutes(15)), Duration.ofDays(7), false),
        clock);
  }

  @Test
  void generatesAndParsesToken() {
    JwtService jwt = service(SECRET, Clock.fixed(NOW, ZoneOffset.UTC));

    String token = jwt.generateAccessToken(user);

    assertThat(jwt.parse(token)).contains(user);
    assertThat(jwt.accessTokenTtlSeconds()).isEqualTo(900);
  }

  @Test
  void carriesAdminFlag() {
    JwtService jwt = service(SECRET, Clock.fixed(NOW, ZoneOffset.UTC));
    AuthenticatedUser admin =
        new AuthenticatedUser(UUID.randomUUID(), "adm@example.com", "Adm", true);

    assertThat(jwt.parse(jwt.generateAccessToken(admin))).contains(admin);
  }

  @Test
  void rejectsExpiredToken() {
    String token = service(SECRET, Clock.fixed(NOW, ZoneOffset.UTC)).generateAccessToken(user);
    JwtService later = service(SECRET, Clock.fixed(NOW.plusSeconds(16 * 60), ZoneOffset.UTC));

    assertThat(later.parse(token)).isEmpty();
  }

  @Test
  void rejectsTokenSignedWithAnotherKey() {
    String other =
        Base64.getEncoder().encodeToString("ffffffffffffffffffffffffffffffff".getBytes());
    String token = service(other, Clock.fixed(NOW, ZoneOffset.UTC)).generateAccessToken(user);

    assertThat(service(SECRET, Clock.fixed(NOW, ZoneOffset.UTC)).parse(token)).isEmpty();
  }

  @Test
  void rejectsGarbage() {
    assertThat(service(SECRET, Clock.systemUTC()).parse("not-a-jwt")).isEmpty();
  }

  @Test
  void refusesShortSecret() {
    String shortSecret = Base64.getEncoder().encodeToString("short".getBytes());
    assertThatThrownBy(() -> service(shortSecret, Clock.systemUTC()))
        .isInstanceOf(IllegalStateException.class);
  }
}
