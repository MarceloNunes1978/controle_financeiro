package com.fincontrol.rule;

import com.fincontrol.account.AccountService;
import com.fincontrol.category.CategoryService;
import com.fincontrol.rule.RuleDtos.PreviewRequest;
import com.fincontrol.rule.RuleDtos.PreviewResponse;
import com.fincontrol.rule.RuleDtos.ReapplyRequest;
import com.fincontrol.rule.RuleDtos.ReapplyResponse;
import com.fincontrol.rule.RuleDtos.RuleRequest;
import com.fincontrol.rule.RuleDtos.RuleResponse;
import com.fincontrol.shared.error.BusinessException;
import com.fincontrol.shared.error.NotFoundException;
import com.fincontrol.tag.Tag;
import com.fincontrol.tag.TagService;
import com.fincontrol.transaction.Transaction;
import com.fincontrol.transaction.TransactionKind;
import com.fincontrol.transaction.TransactionRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.PatternSyntaxException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RuleService {

  private static final int PREVIEW_SAMPLES = 5;

  private final ClassificationRuleRepository repository;
  private final TransactionRepository transactionRepository;
  private final CategoryService categoryService;
  private final AccountService accountService;
  private final TagService tagService;

  @Transactional(readOnly = true)
  public List<RuleResponse> list(UUID userId) {
    return repository.findByUserIdOrderByPriorityAscCreatedAtAsc(userId).stream()
        .map(RuleService::toResponse)
        .toList();
  }

  /** Motor com as regras ativas do usuario, para a importacao. */
  @Transactional(readOnly = true)
  public RuleEngine engineFor(UUID userId) {
    return RuleEngine.of(
        repository.findByUserIdAndActiveTrueOrderByPriorityAscCreatedAtAsc(userId));
  }

  @Transactional
  public RuleResponse create(UUID userId, RuleRequest request) {
    ClassificationRule rule = new ClassificationRule();
    rule.setUserId(userId);
    apply(userId, request, rule);
    return toResponse(repository.save(rule));
  }

  @Transactional
  public RuleResponse update(UUID userId, UUID id, RuleRequest request) {
    ClassificationRule rule = require(userId, id);
    apply(userId, request, rule);
    return toResponse(rule);
  }

  @Transactional
  public void delete(UUID userId, UUID id) {
    repository.delete(require(userId, id));
  }

  /**
   * Reaplica as regras em transacoes existentes. Por padrao so mexe nas que estao sem categoria,
   * preservando classificacoes manuais. Transferencias internas nao sao alteradas.
   */
  @Transactional
  public ReapplyResponse reapply(UUID userId, ReapplyRequest request) {
    RuleEngine engine =
        request.ruleId() != null
            ? RuleEngine.of(List.of(require(userId, request.ruleId())))
            : engineFor(userId);
    List<Transaction> candidates =
        request.onlyUncategorized()
            ? transactionRepository.findByUserIdAndCategoryIsNullAndKindNot(
                userId, TransactionKind.INTERNAL_TRANSFER)
            : transactionRepository.findByUserIdAndKindNot(
                userId, TransactionKind.INTERNAL_TRANSFER);

    int updated = 0;
    for (Transaction tx : candidates) {
      Optional<RuleEngine.Outcome> outcome =
          engine.match(tx.getAccount().getId(), tx.getDescription(), tx.getOriginalDescription());
      if (outcome.isPresent() && applyOutcome(userId, tx, outcome.get())) {
        updated++;
      }
    }
    return new ReapplyResponse(candidates.size(), updated);
  }

  @Transactional(readOnly = true)
  public PreviewResponse preview(UUID userId, PreviewRequest request) {
    Predicate<String> matcher = compile(request.matchType(), request.pattern());
    List<String> matching =
        transactionRepository.findDescriptionsByUserId(userId).stream()
            .filter(d -> matcher.test(d[0]) || (d[1] != null && matcher.test(d[1])))
            .map(d -> d[0])
            .toList();
    return new PreviewResponse(
        matching.size(), matching.stream().distinct().limit(PREVIEW_SAMPLES).toList());
  }

  private boolean applyOutcome(UUID userId, Transaction tx, RuleEngine.Outcome outcome) {
    boolean changed = false;
    if (outcome.markAsTransfer()) {
      tx.setKind(TransactionKind.INTERNAL_TRANSFER);
      tx.setCategory(null);
      changed = true;
    } else if (outcome.categoryId() != null
        && (tx.getCategory() == null || !outcome.categoryId().equals(tx.getCategory().getId()))) {
      tx.setCategory(categoryService.require(userId, outcome.categoryId()));
      changed = true;
    }
    if (!outcome.tagIds().isEmpty()) {
      Set<Tag> tags = tagService.requireAll(userId, outcome.tagIds());
      changed |= tx.getTags().addAll(tags);
    }
    return changed;
  }

  private ClassificationRule require(UUID userId, UUID id) {
    return repository
        .findByIdAndUserId(id, userId)
        .orElseThrow(() -> new NotFoundException("Regra não encontrada."));
  }

  private void apply(UUID userId, RuleRequest request, ClassificationRule rule) {
    compile(request.matchType(), request.pattern());
    boolean transfer = Boolean.TRUE.equals(request.markAsTransfer());
    boolean hasTags = request.tagIds() != null && !request.tagIds().isEmpty();
    if (!transfer && request.categoryId() == null && !hasTags) {
      throw new BusinessException(
          "A regra precisa definir uma categoria, tags ou marcar como transferência interna.");
    }
    if (request.categoryId() != null) {
      categoryService.require(userId, request.categoryId());
    }
    if (request.accountId() != null) {
      accountService.require(userId, request.accountId());
    }
    rule.setPattern(request.pattern().trim());
    rule.setMatchType(request.matchType());
    rule.setAccountId(request.accountId());
    rule.setPriority(request.priority() != null ? request.priority() : 100);
    rule.setCategoryId(transfer ? null : request.categoryId());
    rule.setTags(tagService.requireAll(userId, request.tagIds()));
    rule.setMarkAsTransfer(transfer);
    rule.setActive(request.active() == null || request.active());
  }

  private static Predicate<String> compile(RuleMatchType type, String pattern) {
    try {
      return RuleEngine.matcher(type, pattern);
    } catch (PatternSyntaxException e) {
      throw new BusinessException("Expressão regular inválida: " + e.getDescription());
    } catch (IllegalArgumentException e) {
      throw new BusinessException(e.getMessage());
    }
  }

  private static RuleResponse toResponse(ClassificationRule rule) {
    return new RuleResponse(
        rule.getId(),
        rule.getPattern(),
        rule.getMatchType(),
        rule.getAccountId(),
        rule.getPriority(),
        rule.getCategoryId(),
        rule.getTags().stream().map(Tag::getId).sorted(Comparator.naturalOrder()).toList(),
        rule.isMarkAsTransfer(),
        rule.isActive());
  }
}
