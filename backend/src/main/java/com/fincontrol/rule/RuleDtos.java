package com.fincontrol.rule;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class RuleDtos {

  private RuleDtos() {}

  public record RuleRequest(
      @NotBlank(message = "Informe o texto ou expressão") @Size(max = 200) String pattern,
      @NotNull(message = "Informe o tipo de comparação") RuleMatchType matchType,
      UUID accountId,
      @Min(1) @Max(10000) Integer priority,
      UUID categoryId,
      List<UUID> tagIds,
      Boolean markAsTransfer,
      Boolean active) {}

  public record RuleResponse(
      UUID id,
      String pattern,
      RuleMatchType matchType,
      UUID accountId,
      int priority,
      UUID categoryId,
      List<UUID> tagIds,
      boolean markAsTransfer,
      boolean active) {}

  public record ReapplyRequest(boolean onlyUncategorized, UUID ruleId) {}

  public record ReapplyResponse(int evaluated, int updated) {}

  public record PreviewRequest(
      @NotBlank @Size(max = 200) String pattern, @NotNull RuleMatchType matchType) {}

  public record PreviewResponse(int matches, List<String> samples) {}
}
