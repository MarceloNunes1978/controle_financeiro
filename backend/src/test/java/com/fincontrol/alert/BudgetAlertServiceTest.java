package com.fincontrol.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fincontrol.budget.BudgetAlertLogRepository;
import com.fincontrol.budget.BudgetDtos.BudgetProgress;
import com.fincontrol.budget.BudgetDtos.BudgetStatus;
import com.fincontrol.budget.BudgetService;
import com.fincontrol.shared.time.AppClock;
import com.fincontrol.user.User;
import com.fincontrol.user.UserRepository;
import com.fincontrol.user.UserSettings;
import com.fincontrol.user.UserSettingsRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BudgetAlertServiceTest {

  private static final UUID USER = UUID.randomUUID();
  private static final UUID BUDGET = UUID.randomUUID();
  private static final YearMonth APRIL = YearMonth.of(2026, 4);

  @Mock private BudgetService budgetService;
  @Mock private BudgetAlertLogRepository alertLog;
  @Mock private UserSettingsRepository settingsRepository;
  @Mock private UserRepository userRepository;
  @Mock private AlertMailSender mailSender;

  private BudgetAlertService service;
  private UserSettings settings;

  @BeforeEach
  void setUp() {
    Clock clock = Clock.fixed(Instant.parse("2026-04-15T12:00:00Z"), ZoneOffset.UTC);
    service =
        new BudgetAlertService(
            budgetService,
            alertLog,
            settingsRepository,
            userRepository,
            mailSender,
            new AppClock(clock, "America/Sao_Paulo"));
    settings = new UserSettings(USER, "ana@example.com");
    when(settingsRepository.findById(USER)).thenReturn(Optional.of(settings));
    User user = new User("Ana", "ana@example.com", "x");
    when(userRepository.findById(USER)).thenReturn(Optional.of(user));
    when(alertLog.tryRegister(any(), anyString(), anyInt(), any())).thenReturn(true);
  }

  @Test
  void sendsAlertWhenCrossingFirstThreshold() {
    progress("85");

    List<BudgetAlert> alerts = service.evaluate(USER, List.of(APRIL));

    assertThat(alerts)
        .singleElement()
        .satisfies(
            a -> {
              assertThat(a.thresholds()).containsExactly(80);
              assertThat(a.recipient()).isEqualTo("ana@example.com");
              assertThat(a.userName()).isEqualTo("Ana");
              assertThat(a.month()).isEqualTo(APRIL);
            });
    verify(alertLog).tryRegister(BUDGET, "2026-04", 80, new BigDecimal("85.00"));
    verify(alertLog, never()).tryRegister(eq(BUDGET), anyString(), eq(100), any());
    verify(mailSender).send(alerts.getFirst());
  }

  @Test
  void jumpingPastBothThresholdsSendsSingleEmailWithHighest() {
    progress("105");

    List<BudgetAlert> alerts = service.evaluate(USER, List.of(APRIL));

    assertThat(alerts)
        .singleElement()
        .satisfies(
            a -> {
              assertThat(a.thresholds()).containsExactly(80, 100);
              assertThat(a.highestThreshold()).isEqualTo(100);
            });
  }

  @Test
  void alreadyAlertedThresholdIsNotSentAgain() {
    progress("90");
    when(alertLog.tryRegister(any(), anyString(), anyInt(), any())).thenReturn(false);

    assertThat(service.evaluate(USER, List.of(APRIL))).isEmpty();
    verifyNoInteractions(mailSender);
  }

  @Test
  void belowThresholdsDoesNothing() {
    progress("79.9");

    assertThat(service.evaluate(USER, List.of(APRIL))).isEmpty();
    verifyNoInteractions(alertLog, mailSender);
  }

  @Test
  void disabledAlertsOrMissingEmailSkipEverything() {
    settings.setAlertsEnabled(false);
    assertThat(service.evaluate(USER, List.of(APRIL))).isEmpty();

    settings.setAlertsEnabled(true);
    settings.setAlertEmail(" ");
    assertThat(service.evaluate(USER, List.of(APRIL))).isEmpty();

    verifyNoInteractions(budgetService, mailSender);
  }

  @Test
  void customThresholdsAreRespected() {
    settings.setAlertThresholds(new Integer[] {50, 75});
    progress("60");

    assertThat(service.evaluate(USER, List.of(APRIL)))
        .singleElement()
        .satisfies(a -> assertThat(a.thresholds()).containsExactly(50));
  }

  @Test
  void onlyCurrentAndNextMonthAreEvaluated() {
    progress("150");

    service.evaluate(USER, List.of(APRIL.minusMonths(1), APRIL.plusMonths(2)));

    verifyNoInteractions(budgetService);
  }

  private void progress(String percent) {
    BigDecimal pct = new BigDecimal(percent);
    BudgetProgress p =
        new BudgetProgress(
            BUDGET,
            UUID.randomUUID(),
            "Alimentação",
            "#E76F51",
            "utensils",
            new BigDecimal("100.00"),
            pct.setScale(2),
            new BigDecimal("100.00").subtract(pct),
            pct,
            BudgetStatus.of(pct),
            true);
    when(budgetService.activeProgress(USER, APRIL)).thenReturn(List.of(p));
  }
}
