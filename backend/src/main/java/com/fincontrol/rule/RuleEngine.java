package com.fincontrol.rule;

import com.fincontrol.shared.text.TextNormalizer;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Conjunto de regras pre-compiladas de um usuario. A primeira regra (por prioridade) cuja condicao
 * casa com a descricao vence. Instancias sao imutaveis e baratas de reutilizar num lote.
 */
public final class RuleEngine {

  /** O que uma regra define para a transacao. */
  public record Outcome(UUID ruleId, UUID categoryId, Set<UUID> tagIds, boolean markAsTransfer) {}

  private record CompiledRule(Predicate<String> matcher, UUID accountId, Outcome outcome) {}

  private final List<CompiledRule> rules;

  private RuleEngine(List<CompiledRule> rules) {
    this.rules = rules;
  }

  public static RuleEngine of(List<ClassificationRule> rules) {
    return new RuleEngine(
        rules.stream()
            .filter(ClassificationRule::isActive)
            .map(
                r ->
                    new CompiledRule(
                        matcher(r.getMatchType(), r.getPattern()),
                        r.getAccountId(),
                        new Outcome(
                            r.getId(),
                            r.getCategoryId(),
                            r.getTags().stream()
                                .map(t -> t.getId())
                                .collect(java.util.stream.Collectors.toUnmodifiableSet()),
                            r.isMarkAsTransfer())))
            .toList());
  }

  public static RuleEngine empty() {
    return new RuleEngine(List.of());
  }

  /**
   * Avalia as regras contra a descricao exibida e a original (o padrao pode casar com qualquer uma
   * das duas).
   */
  public Optional<Outcome> match(UUID accountId, String... descriptions) {
    for (CompiledRule rule : rules) {
      if (rule.accountId() != null && !rule.accountId().equals(accountId)) {
        continue;
      }
      for (String description : descriptions) {
        if (description != null && rule.matcher().test(description)) {
          return Optional.of(rule.outcome());
        }
      }
    }
    return Optional.empty();
  }

  /** Valida e compila o padrao; lanca {@link IllegalArgumentException} se for invalido. */
  public static Predicate<String> matcher(RuleMatchType type, String pattern) {
    if (type == RuleMatchType.REGEX) {
      Pattern compiled = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
      return text -> compiled.matcher(text).find();
    }
    String needle = TextNormalizer.normalize(pattern);
    if (needle.isEmpty()) {
      throw new IllegalArgumentException("O padrão da regra não pode ser vazio.");
    }
    return text -> TextNormalizer.normalize(text).contains(needle);
  }
}
