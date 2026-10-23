package com.fincontrol.budget;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Registro de alertas enviados. A unique (budget, mes, limiar) garante idempotencia mesmo com
 * execucoes concorrentes (job diario + importacao).
 */
@Repository
@RequiredArgsConstructor
public class BudgetAlertLogRepository {

  private final JdbcTemplate jdbc;

  /** Registra o alerta; devolve {@code false} se ele ja havia sido registrado. */
  public boolean tryRegister(UUID budgetId, String yearMonth, int threshold, BigDecimal spent) {
    int inserted =
        jdbc.update(
            """
            INSERT INTO budget_alert_log (id, budget_id, year_month, threshold, spent)
            VALUES (gen_random_uuid(), ?, ?, ?, ?)
            ON CONFLICT (budget_id, year_month, threshold) DO NOTHING
            """,
            budgetId,
            yearMonth,
            threshold,
            spent);
    return inserted == 1;
  }

  /** Remove o registro para permitir nova tentativa quando o envio do e-mail falha. */
  public void unregister(UUID budgetId, String yearMonth, int threshold) {
    jdbc.update(
        "DELETE FROM budget_alert_log WHERE budget_id = ? AND year_month = ? AND threshold = ?",
        budgetId,
        yearMonth,
        threshold);
  }
}
