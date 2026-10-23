package com.fincontrol.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fincontrol.shared.security.SecurityProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

  private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
  private static final UUID USER_ID = UUID.randomUUID();

  @Mock private RefreshTokenRepository repository;

  private RefreshTokenService service;

  @BeforeEach
  void setUp() {
    SecurityProperties props =
        new SecurityProperties(
            new SecurityProperties.Jwt("unused", Duration.ofMinutes(15)),
            Duration.ofDays(7),
            false);
    service = new RefreshTokenService(repository, props, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void issueStoresOnlyTheHash() {
    String raw = service.issue(USER_ID);

    ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
    verify(repository).save(captor.capture());
    RefreshToken saved = captor.getValue();
    assertThat(saved.getTokenHash()).isEqualTo(RefreshTokenService.hash(raw)).isNotEqualTo(raw);
    assertThat(saved.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
  }

  @Test
  void consumeRevokesActiveToken() {
    RefreshToken token =
        new RefreshToken(USER_ID, RefreshTokenService.hash("abc"), NOW.plusSeconds(60));
    when(repository.findByTokenHash(any())).thenReturn(Optional.of(token));

    assertThat(service.consume("abc")).isEqualTo(USER_ID);
    assertThat(token.getRevokedAt()).isEqualTo(NOW);
  }

  @Test
  void reuseOfRevokedTokenRevokesAllSessions() {
    RefreshToken token =
        new RefreshToken(USER_ID, RefreshTokenService.hash("abc"), NOW.plusSeconds(60));
    token.setRevokedAt(NOW.minusSeconds(5));
    when(repository.findByTokenHash(any())).thenReturn(Optional.of(token));

    assertThatThrownBy(() -> service.consume("abc")).isInstanceOf(BadCredentialsException.class);
    verify(repository).revokeAllForUser(USER_ID, NOW);
  }

  @Test
  void expiredTokenIsRejected() {
    RefreshToken token =
        new RefreshToken(USER_ID, RefreshTokenService.hash("abc"), NOW.minusSeconds(1));
    when(repository.findByTokenHash(any())).thenReturn(Optional.of(token));

    assertThatThrownBy(() -> service.consume("abc")).isInstanceOf(BadCredentialsException.class);
  }

  @Test
  void unknownTokenIsRejected() {
    when(repository.findByTokenHash(any())).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.consume("nope")).isInstanceOf(BadCredentialsException.class);
  }
}
