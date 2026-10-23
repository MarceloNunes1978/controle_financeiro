package com.fincontrol.budget;

import com.fincontrol.budget.BudgetDtos.BudgetProgress;
import com.fincontrol.budget.BudgetDtos.BudgetRequest;
import com.fincontrol.shared.security.AuthenticatedUser;
import com.fincontrol.shared.time.AppClock;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Orçamentos")
@RestController
@RequestMapping("/api/budgets")
@RequiredArgsConstructor
public class BudgetController {

  private final BudgetService service;
  private final AppClock clock;

  @Operation(summary = "Orçamentos com o progresso (gasto/limite) do mês")
  @GetMapping
  public List<BudgetProgress> list(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Parameter(description = "Mês no formato yyyy-MM (padrão: mês atual)")
          @RequestParam(required = false)
          YearMonth month) {
    return service.progress(user.id(), month != null ? month : clock.currentMonth());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public BudgetProgress create(
      @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody BudgetRequest request) {
    return service.create(user.id(), request, clock.currentMonth());
  }

  @PutMapping("/{id}")
  public BudgetProgress update(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody BudgetRequest request) {
    return service.update(user.id(), id, request, clock.currentMonth());
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    service.delete(user.id(), id);
  }
}
