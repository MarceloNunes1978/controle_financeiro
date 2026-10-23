package com.fincontrol.dashboard;

import com.fincontrol.account.Account;
import com.fincontrol.account.AccountRepository;
import com.fincontrol.account.InvoiceCalendar;
import com.fincontrol.budget.BudgetService;
import com.fincontrol.dashboard.DashboardDtos.CardInvoice;
import com.fincontrol.dashboard.DashboardDtos.DashboardResponse;
import com.fincontrol.dashboard.DashboardDtos.Period;
import com.fincontrol.dashboard.DashboardDtos.Summary;
import com.fincontrol.dashboard.DashboardQueries.Scope;
import com.fincontrol.dashboard.DashboardQueries.Totals;
import com.fincontrol.shared.error.BusinessException;
import com.fincontrol.shared.time.AppClock;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DashboardService {

  private static final int MAX_MONTHS = 36;
  private static final int TOP_EXPENSES = 10;
  private static final int TOP_TAGS = 12;

  private final DashboardQueries queries;
  private final AccountRepository accountRepository;
  private final BudgetService budgetService;
  private final AppClock clock;

  @Transactional(readOnly = true)
  public DashboardResponse dashboard(
      UUID userId, LocalDate from, LocalDate to, List<UUID> accountIds) {
    YearMonth current = clock.currentMonth();
    LocalDate start = from != null ? from : current.atDay(1);
    LocalDate end = to != null ? to : current.atEndOfMonth();
    if (end.isBefore(start)) {
      throw new BusinessException("A data final deve ser posterior à inicial.");
    }
    if (ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(end)) >= MAX_MONTHS) {
      throw new BusinessException("O período máximo é de " + MAX_MONTHS + " meses.");
    }

    Scope scope = new Scope(userId, start, end, accountIds);
    Totals totals = queries.totals(scope);
    List<CardInvoice> invoices = cardInvoices(userId, accountIds);
    BigDecimal invoicesTotal =
        invoices.stream().map(CardInvoice::amount).reduce(BigDecimal.ZERO, BigDecimal::add);

    YearMonth budgetMonth = YearMonth.from(end).isAfter(current) ? current : YearMonth.from(end);
    return new DashboardResponse(
        new Period(start, end),
        new Summary(
            totals.income(),
            totals.expenses(),
            totals.income().subtract(totals.expenses()),
            invoicesTotal),
        queries.byRootCategory(scope, true),
        queries.byRootCategory(scope, false),
        queries.expensesByTag(scope, TOP_TAGS),
        queries.monthly(scope),
        queries.topExpenses(scope, TOP_EXPENSES),
        invoices,
        budgetService.activeProgress(userId, budgetMonth));
  }

  /** Fatura em aberto: a que vence no proximo vencimento a partir de hoje. */
  private List<CardInvoice> cardInvoices(UUID userId, List<UUID> accountIds) {
    LocalDate today = clock.today();
    Map<UUID, LocalDate> dueDates = new LinkedHashMap<>();
    Map<UUID, Account> cards = new LinkedHashMap<>();
    for (Account a : accountRepository.findByUserIdOrderByNicknameAsc(userId)) {
      boolean selected =
          accountIds == null || accountIds.isEmpty() || accountIds.contains(a.getId());
      if (a.isCreditCard()
          && a.isActive()
          && selected
          && a.getClosingDay() != null
          && a.getDueDay() != null) {
        cards.put(a.getId(), a);
        dueDates.put(
            a.getId(), InvoiceCalendar.currentDueDate(today, a.getClosingDay(), a.getDueDay()));
      }
    }
    Map<UUID, BigDecimal> amounts = queries.invoiceAmounts(userId, dueDates);
    return cards.values().stream()
        .map(
            a ->
                new CardInvoice(
                    a.getId(),
                    a.getNickname(),
                    a.getBank(),
                    dueDates.get(a.getId()),
                    amounts.getOrDefault(a.getId(), BigDecimal.ZERO)))
        .toList();
  }
}
