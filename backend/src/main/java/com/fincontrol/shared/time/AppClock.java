package com.fincontrol.shared.time;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** "Hoje" e "mes atual" no fuso do usuario (padrao America/Sao_Paulo), nao no do servidor. */
@Component
public class AppClock {

  private final Clock clock;

  public AppClock(Clock clock, @Value("${app.alerts.zone:America/Sao_Paulo}") String zone) {
    this.clock = clock.withZone(ZoneId.of(zone));
  }

  public LocalDate today() {
    return LocalDate.now(clock);
  }

  public YearMonth currentMonth() {
    return YearMonth.from(today());
  }
}
