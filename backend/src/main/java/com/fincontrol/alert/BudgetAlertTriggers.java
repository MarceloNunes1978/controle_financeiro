package com.fincontrol.alert;

import com.fincontrol.budget.BudgetRepository;
import com.fincontrol.importing.ImportConfirmedEvent;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Disparos da verificacao de orcamentos: apos cada importacao e diariamente. */
@Slf4j
@Component
@RequiredArgsConstructor
public class BudgetAlertTriggers {

  private final BudgetAlertService alertService;
  private final BudgetRepository budgetRepository;

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onImportConfirmed(ImportConfirmedEvent event) {
    try {
      alertService.evaluate(event.userId(), event.affectedMonths());
    } catch (RuntimeException e) {
      // Falha no alerta nunca deve afetar a importacao ja confirmada.
      log.error("Budget alert evaluation failed for user {}", event.userId(), e);
    }
  }

  @Scheduled(cron = "${app.alerts.cron:0 0 8 * * *}", zone = "${app.alerts.zone:America/Sao_Paulo}")
  public void daily() {
    int users = 0;
    for (UUID userId : budgetRepository.findUserIdsWithActiveBudgets()) {
      try {
        alertService.evaluateCurrent(userId);
        users++;
      } catch (RuntimeException e) {
        log.error("Daily budget alert evaluation failed for user {}", userId, e);
      }
    }
    log.info("Daily budget alert job evaluated {} user(s)", users);
  }
}
