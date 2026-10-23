package com.fincontrol.user;

import com.fincontrol.alert.AlertMailSender;
import com.fincontrol.shared.error.BusinessException;
import com.fincontrol.shared.error.NotFoundException;
import com.fincontrol.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.mail.MessagingException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@Tag(name = "Configurações")
@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
public class SettingsController {

  private final UserSettingsRepository repository;
  private final UserRepository userRepository;
  private final AlertMailSender mailSender;

  public record SettingsDto(
      @NotNull Boolean alertsEnabled,
      @Email(message = "E-mail inválido") @Size(max = 180) String alertEmail,
      @NotEmpty(message = "Informe ao menos um limiar")
          @Size(max = 5, message = "No máximo 5 limiares")
          List<
                  @NotNull @Min(value = 1, message = "Limiar mínimo: 1%")
                  @Max(value = 500, message = "Limiar máximo: 500%") Integer>
              alertThresholds) {}

  @GetMapping
  @Transactional(readOnly = true)
  public SettingsDto get(@AuthenticationPrincipal AuthenticatedUser user) {
    return toDto(require(user.id()));
  }

  @PutMapping
  @Transactional
  public SettingsDto update(
      @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody SettingsDto request) {
    if (request.alertsEnabled()
        && (request.alertEmail() == null || request.alertEmail().isBlank())) {
      throw new BusinessException("Informe o e-mail que receberá os alertas.");
    }
    UserSettings settings = require(user.id());
    settings.setAlertsEnabled(request.alertsEnabled());
    settings.setAlertEmail(
        request.alertEmail() == null || request.alertEmail().isBlank()
            ? null
            : request.alertEmail().trim());
    settings.setAlertThresholds(
        request.alertThresholds().stream().distinct().sorted().toArray(Integer[]::new));
    return toDto(settings);
  }

  @Operation(summary = "Envia um e-mail de teste para o endereço de alertas")
  @PostMapping("/test-email")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void testEmail(@AuthenticationPrincipal AuthenticatedUser user) {
    UserSettings settings = require(user.id());
    if (settings.getAlertEmail() == null) {
      throw new BusinessException("Cadastre um e-mail para alertas primeiro.");
    }
    try {
      mailSender.sendTest(settings.getAlertEmail(), user.name());
    } catch (MailException | MessagingException e) {
      log.warn("Test e-mail failed: {}", e.getMessage());
      throw new BusinessException(
          HttpStatus.BAD_GATEWAY,
          "Não foi possível enviar o e-mail. Verifique a configuração SMTP do servidor.");
    }
  }

  private UserSettings require(UUID userId) {
    return repository
        .findById(userId)
        .or(
            () ->
                userRepository
                    .findById(userId)
                    .map(u -> repository.save(new UserSettings(userId, u.getEmail()))))
        .orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
  }

  private static SettingsDto toDto(UserSettings s) {
    return new SettingsDto(
        s.isAlertsEnabled(), s.getAlertEmail(), Arrays.asList(s.getAlertThresholds()));
  }
}
