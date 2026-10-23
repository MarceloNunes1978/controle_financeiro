package com.fincontrol.transaction;

import com.fincontrol.account.Account;
import com.fincontrol.account.AccountService;
import com.fincontrol.category.Category;
import com.fincontrol.category.CategoryRepository;
import com.fincontrol.category.CategoryService;
import com.fincontrol.shared.error.BusinessException;
import com.fincontrol.shared.error.NotFoundException;
import com.fincontrol.shared.web.PageResponse;
import com.fincontrol.tag.Tag;
import com.fincontrol.tag.TagService;
import com.fincontrol.transaction.TransactionDtos.BatchUpdateRequest;
import com.fincontrol.transaction.TransactionDtos.BatchUpdateResponse;
import com.fincontrol.transaction.TransactionDtos.CreateTransactionRequest;
import com.fincontrol.transaction.TransactionDtos.TransactionResponse;
import com.fincontrol.transaction.TransactionDtos.UpdateTransactionRequest;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TransactionService {

  static final int MAX_PAGE_SIZE = 200;
  static final int MAX_EXPORT_ROWS = 50_000;
  private static final Set<String> SORTABLE =
      Set.of("competenceDate", "transactionDate", "amount", "description");

  private final TransactionRepository repository;
  private final AccountService accountService;
  private final CategoryService categoryService;
  private final CategoryRepository categoryRepository;
  private final TagService tagService;
  private final TransactionMapper mapper;

  @Transactional(readOnly = true)
  public PageResponse<TransactionResponse> search(
      UUID userId, TransactionFilter filter, Pageable pageable) {
    PageRequest page =
        PageRequest.of(
            pageable.getPageNumber(),
            Math.min(Math.max(pageable.getPageSize(), 1), MAX_PAGE_SIZE),
            sanitize(pageable.getSort()));
    return PageResponse.of(
        repository.findAll(
            TransactionSpecifications.matching(userId, expandCategories(userId, filter)), page),
        mapper::toResponse);
  }

  @Transactional(readOnly = true)
  public List<TransactionResponse> searchForExport(UUID userId, TransactionFilter filter) {
    List<Transaction> rows =
        repository.findAll(
            TransactionSpecifications.matching(userId, expandCategories(userId, filter)),
            sanitize(Sort.unsorted()));
    if (rows.size() > MAX_EXPORT_ROWS) {
      throw new BusinessException(
          "A exportação está limitada a " + MAX_EXPORT_ROWS + " linhas. Refine os filtros.");
    }
    return rows.stream().map(mapper::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public TransactionResponse get(UUID userId, UUID id) {
    return mapper.toResponse(require(userId, id));
  }

  @Transactional
  public TransactionResponse create(UUID userId, CreateTransactionRequest request) {
    if (request.amount().signum() == 0) {
      throw new BusinessException("O valor não pode ser zero.");
    }
    Account account = accountService.require(userId, request.accountId());
    Transaction tx = new Transaction();
    tx.setUserId(userId);
    tx.setAccount(account);
    tx.setSource(TransactionSource.MANUAL);
    tx.setTransactionDate(request.transactionDate());
    tx.setCompetenceDate(account.competenceDateFor(request.transactionDate()));
    tx.setDescription(request.description().trim());
    tx.setOriginalDescription(request.description().trim());
    tx.setAmount(request.amount());
    tx.setKind(
        request.kind() != null ? request.kind() : TransactionKind.fromAmount(request.amount()));
    tx.setCategory(categoryOrNull(userId, request.categoryId()));
    tx.setTags(tagService.requireAll(userId, request.tagIds()));
    tx.setNotes(blankToNull(request.notes()));
    return mapper.toResponse(repository.save(tx));
  }

  @Transactional
  public TransactionResponse update(UUID userId, UUID id, UpdateTransactionRequest request) {
    Transaction tx = require(userId, id);
    if (tx.getSource() == TransactionSource.MANUAL) {
      if (request.accountId() != null && !request.accountId().equals(tx.getAccount().getId())) {
        tx.setAccount(accountService.require(userId, request.accountId()));
      }
      if (request.amount() != null) {
        if (request.amount().signum() == 0) {
          throw new BusinessException("O valor não pode ser zero.");
        }
        tx.setAmount(request.amount());
      }
      if (request.transactionDate() != null) {
        tx.setTransactionDate(request.transactionDate());
        tx.setCompetenceDate(tx.getAccount().competenceDateFor(request.transactionDate()));
      }
    }
    if (request.competenceDate() != null) {
      tx.setCompetenceDate(request.competenceDate());
    }
    tx.setDescription(request.description().trim());
    tx.setKind(request.kind());
    tx.setCategory(categoryOrNull(userId, request.categoryId()));
    if (request.tagIds() != null) {
      tx.setTags(tagService.requireAll(userId, request.tagIds()));
    }
    tx.setNotes(blankToNull(request.notes()));
    return mapper.toResponse(tx);
  }

  @Transactional
  public BatchUpdateResponse batchUpdate(UUID userId, BatchUpdateRequest request) {
    List<Transaction> txs = repository.findByUserIdAndIdIn(userId, new HashSet<>(request.ids()));
    if (txs.size() != new HashSet<>(request.ids()).size()) {
      throw new NotFoundException("Uma ou mais transações não foram encontradas.");
    }
    Category category =
        Boolean.TRUE.equals(request.clearCategory())
            ? null
            : categoryOrNull(userId, request.categoryId());
    Set<Tag> toAdd = tagService.requireAll(userId, request.addTagIds());
    Set<UUID> toRemove =
        request.removeTagIds() == null ? Set.of() : new HashSet<>(request.removeTagIds());

    for (Transaction tx : txs) {
      if (Boolean.TRUE.equals(request.clearCategory())) {
        tx.setCategory(null);
      } else if (category != null) {
        tx.setCategory(category);
      }
      if (request.kind() != null) {
        tx.setKind(request.kind());
      }
      tx.getTags().removeIf(t -> toRemove.contains(t.getId()));
      tx.getTags().addAll(toAdd);
    }
    return new BatchUpdateResponse(txs.size());
  }

  @Transactional
  public void delete(UUID userId, UUID id) {
    repository.delete(require(userId, id));
  }

  private Transaction require(UUID userId, UUID id) {
    return repository
        .findByIdAndUserId(id, userId)
        .orElseThrow(() -> new NotFoundException("Transação não encontrada."));
  }

  private Category categoryOrNull(UUID userId, UUID categoryId) {
    return categoryId == null ? null : categoryService.require(userId, categoryId);
  }

  /** Filtrar por uma categoria pai inclui as subcategorias. */
  private TransactionFilter expandCategories(UUID userId, TransactionFilter filter) {
    if (filter.categoryIds() == null || filter.categoryIds().isEmpty()) {
      return filter;
    }
    Set<UUID> expanded = new LinkedHashSet<>(filter.categoryIds());
    categoryRepository.findByUserIdOrderByTypeAscNameAsc(userId).stream()
        .filter(c -> c.getParentId() != null && filter.categoryIds().contains(c.getParentId()))
        .forEach(c -> expanded.add(c.getId()));
    return filter.withCategoryIds(List.copyOf(expanded));
  }

  private static Sort sanitize(Sort requested) {
    List<Sort.Order> orders =
        requested.stream().filter(o -> SORTABLE.contains(o.getProperty())).toList();
    Sort base =
        orders.isEmpty()
            ? Sort.by(Sort.Order.desc("competenceDate"), Sort.Order.desc("transactionDate"))
            : Sort.by(orders);
    return base.and(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")));
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.trim();
  }
}
