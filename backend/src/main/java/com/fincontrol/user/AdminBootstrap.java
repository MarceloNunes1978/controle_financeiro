package com.fincontrol.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Promove a administrador, a cada start, os usuarios ja cadastrados listados em ADMIN_EMAILS. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

  private final AdminProperties properties;
  private final UserRepository userRepository;

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    for (String email : properties.emails()) {
      userRepository
          .findByEmailIgnoreCase(email)
          .filter(u -> !u.isAdmin())
          .ifPresent(
              u -> {
                u.promoteToAdmin();
                log.info("User {} promoted to admin", u.getId());
              });
    }
    if (properties.emails().isEmpty() && userRepository.findByRole(UserRole.ADMIN).isEmpty()) {
      log.warn("No admin configured (ADMIN_EMAILS): new registrations can never be approved");
    }
  }
}
