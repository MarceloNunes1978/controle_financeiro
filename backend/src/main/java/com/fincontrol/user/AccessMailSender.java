package com.fincontrol.user;

import com.fincontrol.alert.MailProperties;
import com.fincontrol.shared.config.AsyncConfig;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

/**
 * E-mails do fluxo de aprovacao: aviso aos administradores a cada cadastro e aviso ao usuario
 * aprovado. Enviados so depois do commit e de forma assincrona; falhas apenas ficam no log.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccessMailSender {

  private static final Locale PT_BR = Locale.of("pt", "BR");

  private final JavaMailSender mailSender;
  private final TemplateEngine templateEngine;
  private final MailProperties properties;
  private final UserRepository userRepository;
  private final AdminProperties adminProperties;

  @Async(AsyncConfig.MAIL_EXECUTOR)
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onRegistered(UserRegisteredEvent event) {
    Context ctx = new Context(PT_BR);
    ctx.setVariable("name", event.name());
    ctx.setVariable("email", event.email());
    ctx.setVariable("appUrl", properties.appUrl());
    String html = templateEngine.process("mail/access-request", ctx);
    for (String admin : adminRecipients()) {
      send(admin, "Novo cadastro aguardando aprovação", html);
    }
  }

  @Async(AsyncConfig.MAIL_EXECUTOR)
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onApproved(UserApprovedEvent event) {
    Context ctx = new Context(PT_BR);
    ctx.setVariable("name", event.name());
    ctx.setVariable("appUrl", properties.appUrl());
    send(
        event.email(),
        "Seu acesso ao Controle Financeiro foi aprovado",
        templateEngine.process("mail/access-approved", ctx));
  }

  private List<String> adminRecipients() {
    return Stream.concat(
            adminProperties.emails().stream(),
            userRepository.findByRole(UserRole.ADMIN).stream().map(User::getEmail))
        .distinct()
        .toList();
  }

  private void send(String to, String subject, String html) {
    try {
      MimeMessage message = mailSender.createMimeMessage();
      MimeMessageHelper helper =
          new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
      helper.setFrom(properties.from());
      helper.setTo(to);
      helper.setSubject(subject);
      helper.setText(html, true);
      mailSender.send(message);
    } catch (MailException | MessagingException e) {
      log.error("Failed to send access e-mail '{}': {}", subject, e.getMessage());
    }
  }
}
