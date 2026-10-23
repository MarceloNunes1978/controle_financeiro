package com.fincontrol.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fincontrol.tag.Tag;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.PatternSyntaxException;
import org.junit.jupiter.api.Test;

class RuleEngineTest {

  private final UUID account = UUID.randomUUID();

  @Test
  void containsIgnoresCaseAndAccents() {
    ClassificationRule rule = rule("cacau show", RuleMatchType.CONTAINS, 10);
    RuleEngine engine = RuleEngine.of(List.of(rule));

    assertThat(engine.match(account, "Compra no débito - CACAU SHOW")).isPresent();
    assertThat(engine.match(account, "Padaria")).isEmpty();
  }

  @Test
  void matchesOriginalDescriptionToo() {
    RuleEngine engine = RuleEngine.of(List.of(rule("CPF 111", RuleMatchType.CONTAINS, 10)));
    assertThat(engine.match(account, "Pix enviado - Maria", "Pix - Maria - CPF 111.222"))
        .isPresent();
  }

  @Test
  void lowestPriorityWinsAndInactiveRulesAreIgnored() {
    ClassificationRule generic = rule("uber", RuleMatchType.CONTAINS, 100);
    ClassificationRule specific = rule("uber eats", RuleMatchType.CONTAINS, 10);
    ClassificationRule inactive = rule("uber", RuleMatchType.CONTAINS, 1);
    inactive.setActive(false);
    // a ordem por prioridade vem do repositorio
    RuleEngine engine = RuleEngine.of(List.of(inactive, specific, generic));

    assertThat(engine.match(account, "UBER EATS PEDIDO"))
        .get()
        .extracting(RuleEngine.Outcome::ruleId)
        .isEqualTo(specific.getId());
    assertThat(engine.match(account, "UBER TRIP"))
        .get()
        .extracting(RuleEngine.Outcome::ruleId)
        .isEqualTo(generic.getId());
  }

  @Test
  void accountScopedRuleOnlyMatchesThatAccount() {
    ClassificationRule rule = rule("academia", RuleMatchType.CONTAINS, 10);
    rule.setAccountId(account);
    RuleEngine engine = RuleEngine.of(List.of(rule));

    assertThat(engine.match(account, "SUA ACADEMIA")).isPresent();
    assertThat(engine.match(UUID.randomUUID(), "SUA ACADEMIA")).isEmpty();
  }

  @Test
  void regexAndOutcome() {
    ClassificationRule rule = rule("^(99APP|UBER)", RuleMatchType.REGEX, 10);
    Tag tag = new Tag();
    tag.setId(UUID.randomUUID());
    rule.setTags(Set.of(tag));
    rule.setMarkAsTransfer(false);

    RuleEngine.Outcome outcome =
        RuleEngine.of(List.of(rule)).match(account, "99app *99App").orElseThrow();

    assertThat(outcome.categoryId()).isEqualTo(rule.getCategoryId());
    assertThat(outcome.tagIds()).containsExactly(tag.getId());
  }

  @Test
  void invalidPatternsAreRejected() {
    assertThatThrownBy(() -> RuleEngine.matcher(RuleMatchType.REGEX, "([a-z"))
        .isInstanceOf(PatternSyntaxException.class);
    assertThatThrownBy(() -> RuleEngine.matcher(RuleMatchType.CONTAINS, "   "))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static ClassificationRule rule(String pattern, RuleMatchType type, int priority) {
    ClassificationRule rule = new ClassificationRule();
    rule.setId(UUID.randomUUID());
    rule.setPattern(pattern);
    rule.setMatchType(type);
    rule.setPriority(priority);
    rule.setCategoryId(UUID.randomUUID());
    return rule;
  }
}
