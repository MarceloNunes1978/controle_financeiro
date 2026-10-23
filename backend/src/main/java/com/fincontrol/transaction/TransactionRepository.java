package com.fincontrol.transaction;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface TransactionRepository
    extends JpaRepository<Transaction, UUID>, JpaSpecificationExecutor<Transaction> {

  @Override
  @EntityGraph(attributePaths = {"account", "category"})
  Page<Transaction> findAll(Specification<Transaction> spec, Pageable pageable);

  @Override
  @EntityGraph(attributePaths = {"account", "category"})
  List<Transaction> findAll(Specification<Transaction> spec, Sort sort);

  @EntityGraph(attributePaths = {"account", "category", "tags"})
  Optional<Transaction> findByIdAndUserId(UUID id, UUID userId);

  @EntityGraph(attributePaths = {"tags"})
  List<Transaction> findByUserIdAndIdIn(UUID userId, Collection<UUID> ids);

  @Query(
      "select t.dedupHash from Transaction t where t.account.id = :accountId and t.dedupHash in :hashes")
  List<String> findExistingHashes(UUID accountId, Collection<String> hashes);

  @Query(
      "select t from Transaction t where t.account.id = :accountId"
          + " and t.transactionDate between :from and :to order by t.transactionDate, t.createdAt")
  List<Transaction> findByAccountAndDateRange(UUID accountId, LocalDate from, LocalDate to);

  @EntityGraph(attributePaths = {"account", "category", "tags"})
  List<Transaction> findByUserIdAndCategoryIsNullAndKindNot(UUID userId, TransactionKind kind);

  @EntityGraph(attributePaths = {"account", "category", "tags"})
  List<Transaction> findByUserIdAndKindNot(UUID userId, TransactionKind kind);

  @Query("select t.description, t.originalDescription from Transaction t where t.userId = :userId")
  List<String[]> findDescriptionsByUserId(UUID userId);

  @EntityGraph(attributePaths = {"account"})
  List<Transaction> findByUserIdAndImportBatchId(UUID userId, UUID importBatchId);

  /** Candidatas a contrapartida de uma transferencia entre contas proprias. */
  @Query(
      """
      select t from Transaction t
      where t.userId = :userId
        and t.account.id <> :accountId
        and t.amount = :amount
        and t.transactionDate between :from and :to
        and t.transferPairId is null
      order by t.transactionDate
      """)
  List<Transaction> findTransferCandidates(
      UUID userId,
      UUID accountId,
      java.math.BigDecimal amount,
      java.time.LocalDate from,
      java.time.LocalDate to);
}
