package com.fincontrol.user;

import com.fincontrol.auth.RefreshTokenRepository;
import com.fincontrol.shared.error.BusinessException;
import com.fincontrol.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Aprovacao e bloqueio de cadastros pelos administradores. */
@Service
@RequiredArgsConstructor
public class UserAdminService {

  private final UserRepository userRepository;
  private final RefreshTokenRepository refreshTokenRepository;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  public record AdminUserResponse(
      UUID id,
      String name,
      String email,
      UserRole role,
      UserStatus status,
      Instant createdAt,
      Instant reviewedAt) {}

  @Transactional(readOnly = true)
  public List<AdminUserResponse> list(UserStatus status) {
    List<User> users =
        status == null
            ? userRepository.findAllByOrderByCreatedAtDesc()
            : userRepository.findByStatusOrderByCreatedAtDesc(status);
    return users.stream().map(UserAdminService::toResponse).toList();
  }

  @Transactional
  public AdminUserResponse approve(UUID id) {
    User user = require(id);
    if (user.getStatus() != UserStatus.APPROVED) {
      user.setStatus(UserStatus.APPROVED);
      user.setReviewedAt(clock.instant());
      events.publishEvent(new UserApprovedEvent(user.getName(), user.getEmail()));
    }
    return toResponse(user);
  }

  /** Recusa um cadastro pendente ou bloqueia um usuario aprovado, encerrando suas sessoes. */
  @Transactional
  public AdminUserResponse reject(UUID id, UUID adminId) {
    User user = require(id);
    if (user.getId().equals(adminId) || user.isAdmin()) {
      throw new BusinessException("Não é possível bloquear um administrador.");
    }
    if (user.getStatus() != UserStatus.REJECTED) {
      Instant now = clock.instant();
      user.setStatus(UserStatus.REJECTED);
      user.setReviewedAt(now);
      refreshTokenRepository.revokeAllForUser(user.getId(), now);
    }
    return toResponse(user);
  }

  private User require(UUID id) {
    return userRepository
        .findById(id)
        .orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
  }

  private static AdminUserResponse toResponse(User u) {
    return new AdminUserResponse(
        u.getId(),
        u.getName(),
        u.getEmail(),
        u.getRole(),
        u.getStatus(),
        u.getCreatedAt(),
        u.getReviewedAt());
  }
}
