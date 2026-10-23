package com.fincontrol.budget;

import static org.assertj.core.api.Assertions.assertThat;

import com.fincontrol.budget.BudgetDtos.BudgetProgress;
import com.fincontrol.budget.BudgetDtos.BudgetStatus;
import com.fincontrol.budget.SpendingQueries.CategorySpending;
import com.fincontrol.category.Category;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BudgetServiceTest {

  private final UUID food = UUID.randomUUID();
  private final UUID restaurants = UUID.randomUUID();
  private final UUID transport = UUID.randomUUID();

  private final List<CategorySpending> spending =
      List.of(
          new CategorySpending(food, null, new BigDecimal("100.00")),
          new CategorySpending(restaurants, food, new BigDecimal("250.00")),
          new CategorySpending(transport, null, new BigDecimal("80.00")),
          new CategorySpending(null, null, new BigDecimal("20.00")));

  @Test
  void generalBudgetSumsAllExpenses() {
    assertThat(BudgetService.spentFor(budget(null), spending)).isEqualByComparingTo("450.00");
  }

  @Test
  void categoryBudgetIncludesSubcategories() {
    assertThat(BudgetService.spentFor(budget(food), spending)).isEqualByComparingTo("350.00");
    assertThat(BudgetService.spentFor(budget(restaurants), spending))
        .isEqualByComparingTo("250.00");
    assertThat(BudgetService.spentFor(budget(UUID.randomUUID()), spending))
        .isEqualByComparingTo("0");
  }

  @Test
  void progressComputesPercentRemainingAndStatus() {
    Budget b = budget(food);
    b.setAmount(new BigDecimal("400.00"));
    Category category = new Category();
    category.setName("Alimentação");
    category.setColor("#E76F51");
    category.setIcon("utensils");

    BudgetProgress p = BudgetService.toProgress(b, new BigDecimal("350.00"), category);

    assertThat(p.percent()).isEqualByComparingTo("87.5");
    assertThat(p.remaining()).isEqualByComparingTo("50.00");
    assertThat(p.status()).isEqualTo(BudgetStatus.WARNING);
    assertThat(p.name()).isEqualTo("Alimentação");
  }

  @Test
  void refundsGreaterThanExpensesNeverProduceNegativeSpending() {
    Budget b = budget(null);
    BudgetProgress p = BudgetService.toProgress(b, new BigDecimal("-30.00"), null);
    assertThat(p.spent()).isEqualByComparingTo("0");
    assertThat(p.name()).isEqualTo("Limite mensal geral");
  }

  @ParameterizedTest
  @CsvSource({"0,OK", "69.9,OK", "70,WARNING", "99.9,WARNING", "100,EXCEEDED", "180,EXCEEDED"})
  void statusBands(String percent, BudgetStatus expected) {
    assertThat(BudgetStatus.of(new BigDecimal(percent))).isEqualTo(expected);
  }

  private Budget budget(UUID categoryId) {
    Budget b = new Budget();
    b.setId(UUID.randomUUID());
    b.setCategoryId(categoryId);
    b.setAmount(new BigDecimal("100.00"));
    return b;
  }
}
