package com.fincontrol.budget;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public final class BudgetDtos {

  private BudgetDtos() {}

  /** {@code categoryId} nulo = limite mensal geral. */
  public record BudgetRequest(
      UUID categoryId,
      @NotNull(message = "Informe o limite")
          @DecimalMin(value = "0.01", message = "O limite deve ser maior que zero")
          @Digits(integer = 17, fraction = 2)
          BigDecimal amount,
      Boolean active) {}

  public enum BudgetStatus {
    /** Abaixo de 70%. */
    OK,
    /** Entre 70% e 99%. */
    WARNING,
    /** 100% ou mais. */
    EXCEEDED;

    public static BudgetStatus of(BigDecimal percent) {
      if (percent.compareTo(BigDecimal.valueOf(100)) >= 0) {
        return EXCEEDED;
      }
      return percent.compareTo(BigDecimal.valueOf(70)) >= 0 ? WARNING : OK;
    }
  }

  public record BudgetProgress(
      UUID id,
      UUID categoryId,
      String name,
      String color,
      String icon,
      BigDecimal amount,
      BigDecimal spent,
      BigDecimal remaining,
      BigDecimal percent,
      BudgetStatus status,
      boolean active) {}
}
