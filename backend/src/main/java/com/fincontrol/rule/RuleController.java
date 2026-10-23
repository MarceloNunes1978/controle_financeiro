package com.fincontrol.rule;

import com.fincontrol.rule.RuleDtos.PreviewRequest;
import com.fincontrol.rule.RuleDtos.PreviewResponse;
import com.fincontrol.rule.RuleDtos.ReapplyRequest;
import com.fincontrol.rule.RuleDtos.ReapplyResponse;
import com.fincontrol.rule.RuleDtos.RuleRequest;
import com.fincontrol.rule.RuleDtos.RuleResponse;
import com.fincontrol.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Regras de auto-classificação")
@RestController
@RequestMapping("/api/rules")
@RequiredArgsConstructor
public class RuleController {

  private final RuleService service;

  @GetMapping
  public List<RuleResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
    return service.list(user.id());
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public RuleResponse create(
      @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody RuleRequest request) {
    return service.create(user.id(), request);
  }

  @PutMapping("/{id}")
  public RuleResponse update(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody RuleRequest request) {
    return service.update(user.id(), id, request);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    service.delete(user.id(), id);
  }

  @Operation(summary = "Reaplica as regras nas transações existentes")
  @PostMapping("/reapply")
  public ReapplyResponse reapply(
      @AuthenticationPrincipal AuthenticatedUser user, @RequestBody ReapplyRequest request) {
    return service.reapply(user.id(), request);
  }

  @Operation(summary = "Mostra quantas transações existentes casariam com um padrão")
  @PostMapping("/preview")
  public PreviewResponse preview(
      @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody PreviewRequest request) {
    return service.preview(user.id(), request);
  }
}
