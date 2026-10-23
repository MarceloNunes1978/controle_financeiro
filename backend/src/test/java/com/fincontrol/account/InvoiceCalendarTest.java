package com.fincontrol.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class InvoiceCalendarTest {

  @ParameterizedTest(name = "compra {0} (fecha {1}, vence {2}) -> {3}")
  @CsvSource({
    // vencimento depois do fechamento: mesmo mes do fechamento
    "2026-03-01, 4, 11, 2026-03-11",
    "2026-03-04, 4, 11, 2026-03-11",
    "2026-03-05, 4, 11, 2026-04-11",
    "2026-12-20, 4, 11, 2027-01-11",
    // vencimento antes do fechamento: mes seguinte ao fechamento
    "2026-03-10, 28, 5, 2026-04-05",
    "2026-03-29, 28, 5, 2026-05-05",
    // dias inexistentes no mes sao ajustados para o ultimo dia
    "2026-02-28, 30, 10, 2026-03-10",
    "2026-01-15, 25, 31, 2026-01-31",
    "2026-02-15, 25, 31, 2026-02-28",
  })
  void computesDueDate(LocalDate purchase, int closingDay, int dueDay, LocalDate expected) {
    assertThat(InvoiceCalendar.dueDateFor(purchase, closingDay, dueDay)).isEqualTo(expected);
  }
}
