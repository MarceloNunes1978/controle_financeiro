package com.fincontrol.alert;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * Alerta a enviar. {@code thresholds} sao todos os limiares cruzados agora (ex.: 80 e 100 quando o
 * gasto salta de 50% para 105%); o e-mail destaca o maior.
 */
public record BudgetAlert(
    UUID budgetId,
    String recipient,
    String userName,
    String budgetName,
    YearMonth month,
    List<Integer> thresholds,
    BigDecimal limit,
    BigDecimal spent,
    BigDecimal percent) {

  public int highestThreshold() {
    return thresholds.stream().mapToInt(Integer::intValue).max().orElse(0);
  }
}
