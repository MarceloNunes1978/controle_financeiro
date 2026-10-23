package com.fincontrol.alert;

import com.fincontrol.budget.BudgetAlertLogRepository;
import com.fincontrol.shared.config.AsyncConfig;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.format.TextStyle;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

/** Envia e-mails de forma assincrona com templates Thymeleaf. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertMailSender {

  private static final Locale PT_BR = Locale.of("pt", "BR");

  private final JavaMailSender mailSender;
  private final TemplateEngine templateEngine;
  private final MailProperties properties;
  private final BudgetAlertLogRepository alertLog;

  @Async(AsyncConfig.MAIL_EXECUTOR)
  public void send(BudgetAlert alert) {
    boolean exceeded = alert.highestThreshold() >= 100;
    String subject =
        exceeded
            ? "Orçamento estourado: " + alert.budgetName()
            : "Orçamento em " + alert.highestThreshold() + "%: " + alert.budgetName();

    Context ctx = new Context(PT_BR);
    ctx.setVariable("alert", alert);
    ctx.setVariable("exceeded", exceeded);
    ctx.setVariable("monthLabel", monthLabel(alert));
    ctx.setVariable("limit", money(alert.limit()));
    ctx.setVariable("spent", money(alert.spent()));
    ctx.setVariable("remaining", money(alert.limit().subtract(alert.spent()).max(BigDecimal.ZERO)));
    ctx.setVariable(
        "exceededBy", money(alert.spent().subtract(alert.limit()).max(BigDecimal.ZERO)));
    ctx.setVariable("percent", alert.percent().stripTrailingZeros().toPlainString());
    ctx.setVariable("barWidth", alert.percent().min(BigDecimal.valueOf(100)).intValue());
    ctx.setVariable("appUrl", properties.appUrl());
    try {
      deliver(alert.recipient(), subject, templateEngine.process("mail/budget-alert", ctx));
    } catch (MailException | MessagingException e) {
      log.error("Failed to send budget alert {} to user: {}", alert.budgetId(), e.getMessage());
      // Permite nova tentativa no proximo job diario.
      alert
          .thresholds()
          .forEach(t -> alertLog.unregister(alert.budgetId(), alert.month().toString(), t));
    }
  }

  /** Envio sincrono usado pelo botao "enviar e-mail de teste" (o erro volta para a tela). */
  public void sendTest(String recipient, String userName) throws MessagingException {
    Context ctx = new Context(PT_BR);
    ctx.setVariable("userName", userName);
    ctx.setVariable("appUrl", properties.appUrl());
    deliver(
        recipient,
        "Teste de alertas do Controle Financeiro",
        templateEngine.process("mail/test", ctx));
  }

  private void deliver(String to, String subject, String html) throws MessagingException {
    MimeMessage message = mailSender.createMimeMessage();
    MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
    helper.setFrom(properties.from());
    helper.setTo(to);
    helper.setSubject(subject);
    helper.setText(html, true);
    mailSender.send(message);
  }

  private static String money(BigDecimal value) {
    return NumberFormat.getCurrencyInstance(PT_BR).format(value);
  }

  private static String monthLabel(BudgetAlert alert) {
    String month = alert.month().getMonth().getDisplayName(TextStyle.FULL, PT_BR);
    return month + " de " + alert.month().getYear();
  }
}
