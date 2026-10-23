package com.fincontrol.budget;

import com.fincontrol.budget.BudgetDtos.BudgetProgress;
import com.fincontrol.budget.BudgetDtos.BudgetRequest;
import com.fincontrol.budget.BudgetDtos.BudgetStatus;
import com.fincontrol.budget.SpendingQueries.CategorySpending;
import com.fincontrol.category.Category;
import com.fincontrol.category.CategoryRepository;
import com.fincontrol.category.CategoryService;
import com.fincontrol.category.CategoryType;
import com.fincontrol.shared.error.BusinessException;
import com.fincontrol.shared.error.ConflictException;
import com.fincontrol.shared.error.NotFoundException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BudgetService {

  private static final String GENERAL_NAME = "Limite mensal geral";
  private static final String GENERAL_COLOR = "#0F4C5C";

  private final BudgetRepository repository;
  private final CategoryService categoryService;
  private final CategoryRepository categoryRepository;
  private final SpendingQueries spendingQueries;

  @Transactional(readOnly = true)
  public List<BudgetProgress> progress(UUID userId, YearMonth month) {
    return progressFor(userId, month, repository.findByUserIdOrderByCreatedAtAsc(userId));
  }

  /** Progresso apenas dos orcamentos ativos (usado pelos alertas). */
  @Transactional(readOnly = true)
  public List<BudgetProgress> activeProgress(UUID userId, YearMonth month) {
    return progressFor(userId, month, repository.findByUserIdAndActiveTrue(userId));
  }

  @Transactional
  public BudgetProgress create(UUID userId, BudgetRequest request, YearMonth month) {
    validateCategory(userId, request.categoryId());
    if (repository.existsForScope(userId, request.categoryId())) {
      throw new ConflictException(
          request.categoryId() == null
              ? "Já existe um limite mensal geral."
              : "Já existe um orçamento para esta categoria.");
    }
    Budget budget = new Budget();
    budget.setUserId(userId);
    budget.setCategoryId(request.categoryId());
    budget.setAmount(request.amount());
    budget.setActive(request.active() == null || request.active());
    repository.save(budget);
    return single(userId, month, budget);
  }

  @Transactional
  public BudgetProgress update(UUID userId, UUID id, BudgetRequest request, YearMonth month) {
    Budget budget = require(userId, id);
    if (!Objects.equals(budget.getCategoryId(), request.categoryId())) {
      throw new BusinessException("Não é possível trocar a categoria de um orçamento. Crie outro.");
    }
    budget.setAmount(request.amount());
    if (request.active() != null) {
      budget.setActive(request.active());
    }
    return single(userId, month, budget);
  }

  @Transactional
  public void delete(UUID userId, UUID id) {
    repository.delete(require(userId, id));
  }

  private BudgetProgress single(UUID userId, YearMonth month, Budget budget) {
    return progressFor(userId, month, List.of(budget)).getFirst();
  }

  private List<BudgetProgress> progressFor(UUID userId, YearMonth month, List<Budget> budgets) {
    if (budgets.isEmpty()) {
      return List.of();
    }
    List<CategorySpending> spending =
        spendingQueries.expensesByCategory(userId, month.atDay(1), month.atEndOfMonth());
    Map<UUID, Category> categories =
        categoryRepository.findByUserIdOrderByTypeAscNameAsc(userId).stream()
            .collect(Collectors.toMap(Category::getId, Function.identity()));

    return budgets.stream()
        .map(b -> toProgress(b, spentFor(b, spending), categories.get(b.getCategoryId())))
        .sorted(
            Comparator.comparing((BudgetProgress p) -> p.categoryId() != null)
                .thenComparing(BudgetProgress::percent, Comparator.reverseOrder()))
        .toList();
  }

  /** Gasto do orcamento: tudo (geral), a categoria e suas subcategorias, ou so a subcategoria. */
  static BigDecimal spentFor(Budget budget, List<CategorySpending> spending) {
    return spending.stream()
        .filter(
            s ->
                budget.isGeneral()
                    || budget.getCategoryId().equals(s.categoryId())
                    || budget.getCategoryId().equals(s.parentId()))
        .map(CategorySpending::spent)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  static BudgetProgress toProgress(Budget budget, BigDecimal spent, Category category) {
    BigDecimal effectiveSpent = spent.max(BigDecimal.ZERO);
    BigDecimal percent =
        effectiveSpent
            .multiply(BigDecimal.valueOf(100))
            .divide(budget.getAmount(), 1, RoundingMode.HALF_UP);
    return new BudgetProgress(
        budget.getId(),
        budget.getCategoryId(),
        category != null ? category.getName() : GENERAL_NAME,
        category != null ? category.getColor() : GENERAL_COLOR,
        category != null ? category.getIcon() : "wallet",
        budget.getAmount(),
        effectiveSpent,
        budget.getAmount().subtract(effectiveSpent),
        percent,
        BudgetStatus.of(percent),
        budget.isActive());
  }

  private void validateCategory(UUID userId, UUID categoryId) {
    if (categoryId != null
        && categoryService.require(userId, categoryId).getType() != CategoryType.EXPENSE) {
      throw new BusinessException("Orçamentos só podem ser definidos para categorias de despesa.");
    }
  }

  private Budget require(UUID userId, UUID id) {
    return repository
        .findByIdAndUserId(id, userId)
        .orElseThrow(() -> new NotFoundException("Orçamento não encontrado."));
  }
}
