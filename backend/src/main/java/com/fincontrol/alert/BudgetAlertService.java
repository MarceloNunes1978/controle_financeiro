package com.fincontrol.alert;

import com.fincontrol.budget.BudgetAlertLogRepository;
import com.fincontrol.budget.BudgetDtos.BudgetProgress;
import com.fincontrol.budget.BudgetService;
import com.fincontrol.shared.time.AppClock;
import com.fincontrol.user.User;
import com.fincontrol.user.UserRepository;
import com.fincontrol.user.UserSettings;
import com.fincontrol.user.UserSettingsRepository;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Verifica se os orcamentos cruzaram os limiares configurados e dispara e-mails. Cada (orcamento,
 * mes, limiar) gera no maximo um alerta, garantido pela tabela {@code budget_alert_log}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BudgetAlertService {

  private final BudgetService budgetService;
  private final BudgetAlertLogRepository alertLog;
  private final UserSettingsRepository settingsRepository;
  private final UserRepository userRepository;
  private final AlertMailSender mailSender;
  private final AppClock clock;

  /**
   * Avalia os meses relevantes: o atual e o proximo (compras no cartao hoje entram na fatura que
   * vence no mes seguinte). Meses passados nao geram alerta.
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public List<BudgetAlert> evaluate(UUID userId, Collection<YearMonth> candidates) {
    YearMonth current = clock.currentMonth();
    List<YearMonth> months =
        candidates.stream()
            .filter(m -> !m.isBefore(current) && !m.isAfter(current.plusMonths(1)))
            .distinct()
            .sorted()
            .toList();
    if (months.isEmpty()) {
      return List.of();
    }
    Optional<UserSettings> settings = settingsRepository.findById(userId);
    if (settings.isEmpty()
        || !settings.get().isAlertsEnabled()
        || settings.get().getAlertEmail() == null
        || settings.get().getAlertEmail().isBlank()) {
      return List.of();
    }
    String userName = userRepository.findById(userId).map(User::getName).orElse("");
    List<Integer> thresholds =
        Arrays.stream(settings.get().getAlertThresholds()).sorted().distinct().toList();

    List<BudgetAlert> alerts = new ArrayList<>();
    for (YearMonth month : months) {
      for (BudgetProgress progress : budgetService.activeProgress(userId, month)) {
        List<Integer> crossed = newlyCrossed(progress, month, thresholds);
        if (!crossed.isEmpty()) {
          alerts.add(
              new BudgetAlert(
                  progress.id(),
                  settings.get().getAlertEmail(),
                  userName,
                  progress.name(),
                  month,
                  crossed,
                  progress.amount(),
                  progress.spent(),
                  progress.percent()));
        }
      }
    }
    sendAfterCommit(alerts);
    if (!alerts.isEmpty()) {
      log.info("Queued {} budget alert(s) for user {}", alerts.size(), userId);
    }
    return alerts;
  }

  /** O e-mail so sai depois que o registro de idempotencia foi gravado. */
  private void sendAfterCommit(List<BudgetAlert> alerts) {
    if (alerts.isEmpty()) {
      return;
    }
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              alerts.forEach(mailSender::send);
            }
          });
    } else {
      alerts.forEach(mailSender::send);
    }
  }

  public List<BudgetAlert> evaluateCurrent(UUID userId) {
    YearMonth current = clock.currentMonth();
    return evaluate(userId, List.of(current, current.plusMonths(1)));
  }

  private List<Integer> newlyCrossed(
      BudgetProgress progress, YearMonth month, List<Integer> thresholds) {
    List<Integer> crossed = new ArrayList<>();
    for (int threshold : thresholds) {
      if (progress.percent().compareTo(BigDecimal.valueOf(threshold)) >= 0
          && alertLog.tryRegister(progress.id(), month.toString(), threshold, progress.spent())) {
        crossed.add(threshold);
      }
    }
    return crossed;
  }
}
