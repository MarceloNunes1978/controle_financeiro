package com.fincontrol.account;

import java.time.LocalDate;
import java.time.YearMonth;

/** Calculo de fechamento e vencimento de faturas de cartao. */
public final class InvoiceCalendar {

  private InvoiceCalendar() {}

  /**
   * Compras ate o dia de fechamento (inclusive) entram na fatura que fecha naquele mes; depois
   * disso, na do mes seguinte. O vencimento cai no mesmo mes do fechamento quando o dia de
   * vencimento e posterior ao de fechamento, senao no mes seguinte.
   */
  public static LocalDate dueDateFor(LocalDate purchaseDate, int closingDay, int dueDay) {
    YearMonth closingMonth = YearMonth.from(purchaseDate);
    if (purchaseDate.getDayOfMonth() > clamp(closingMonth, closingDay)) {
      closingMonth = closingMonth.plusMonths(1);
    }
    YearMonth dueMonth = dueDay > closingDay ? closingMonth : closingMonth.plusMonths(1);
    return dueMonth.atDay(clamp(dueMonth, dueDay));
  }

  /** Data de vencimento da fatura que contem a data de referencia (usada para "fatura atual"). */
  public static LocalDate currentDueDate(LocalDate today, int closingDay, int dueDay) {
    return dueDateFor(today, closingDay, dueDay);
  }

  private static int clamp(YearMonth month, int day) {
    return Math.min(day, month.lengthOfMonth());
  }
}
