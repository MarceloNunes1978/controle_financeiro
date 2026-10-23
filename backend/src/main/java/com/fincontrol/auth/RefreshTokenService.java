package com.fincontrol.auth;

import com.fincontrol.shared.security.SecurityProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh tokens opacos com rotacao: cada uso revoga o token atual e emite outro. Reutilizar um
 * token ja revogado indica vazamento, entao todas as sessoes do usuario sao revogadas.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

  private static final SecureRandom RANDOM = new SecureRandom();

  private final RefreshTokenRepository repository;
  private final SecurityProperties properties;
  private final Clock clock;

  @Transactional
  public String issue(UUID userId) {
    byte[] bytes = new byte[32];
    RANDOM.nextBytes(bytes);
    String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    Instant expiresAt = clock.instant().plus(properties.refreshTokenTtl());
    repository.save(new RefreshToken(userId, hash(raw), expiresAt));
    return raw;
  }

  /** Valida e revoga o token informado, devolvendo o dono. */
  @Transactional(noRollbackFor = BadCredentialsException.class)
  public UUID consume(String raw) {
    Instant now = clock.instant();
    RefreshToken token =
        repository
            .findByTokenHash(hash(raw))
            .orElseThrow(() -> new BadCredentialsException("Refresh token desconhecido"));
    if (token.getRevokedAt() != null) {
      log.warn("Refresh token reuse detected for user {}", token.getUserId());
      repository.revokeAllForUser(token.getUserId(), now);
      throw new BadCredentialsException("Refresh token reutilizado");
    }
    if (!token.isActive(now)) {
      throw new BadCredentialsException("Refresh token expirado");
    }
    token.setRevokedAt(now);
    return token.getUserId();
  }

  @Transactional
  public void revoke(String raw) {
    repository
        .findByTokenHash(hash(raw))
        .filter(t -> t.getRevokedAt() == null)
        .ifPresent(t -> t.setRevokedAt(clock.instant()));
  }

  @Scheduled(cron = "0 30 3 * * *")
  @Transactional
  public void purgeExpired() {
    int removed = repository.deleteExpiredBefore(clock.instant());
    if (removed > 0) {
      log.info("Purged {} expired refresh tokens", removed);
    }
  }

  static String hash(String raw) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
