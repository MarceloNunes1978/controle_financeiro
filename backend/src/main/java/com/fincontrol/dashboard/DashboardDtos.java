package com.fincontrol.dashboard;

import com.fincontrol.account.Bank;
import com.fincontrol.budget.BudgetDtos.BudgetProgress;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class DashboardDtos {

  private DashboardDtos() {}

  public record Period(LocalDate from, LocalDate to) {}

  /** Receitas, despesas e saldo do periodo (transferencias internas excluidas). */
  public record Summary(
      BigDecimal income, BigDecimal expenses, BigDecimal balance, BigDecimal cardInvoicesTotal) {}

  /** Total por categoria principal (subcategorias somadas); {@code id} nulo = sem categoria. */
  public record CategoryTotal(
      UUID id, String name, String color, String icon, BigDecimal total, BigDecimal percent) {}

  public record TagTotal(UUID id, String name, String color, BigDecimal total) {}

  /** {@code month} no formato yyyy-MM. */
  public record MonthlyTotal(String month, BigDecimal income, BigDecimal expenses) {}

  public record TopExpense(
      UUID id,
      String description,
      LocalDate transactionDate,
      BigDecimal amount,
      String accountNickname,
      UUID categoryId,
      String categoryName,
      String categoryColor,
      String categoryIcon) {}

  /** Fatura em aberto do cartao: lancamentos com competencia no proximo vencimento. */
  public record CardInvoice(
      UUID accountId, String nickname, Bank bank, LocalDate dueDate, BigDecimal amount) {}

  public record DashboardResponse(
      Period period,
      Summary summary,
      List<CategoryTotal> expensesByCategory,
      List<CategoryTotal> incomeByCategory,
      List<TagTotal> expensesByTag,
      List<MonthlyTotal> monthly,
      List<TopExpense> topExpenses,
      List<CardInvoice> cardInvoices,
      List<BudgetProgress> budgets) {}
}
