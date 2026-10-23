package com.fincontrol.budget;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {

  List<Budget> findByUserIdOrderByCreatedAtAsc(UUID userId);

  List<Budget> findByUserIdAndActiveTrue(UUID userId);

  Optional<Budget> findByIdAndUserId(UUID id, UUID userId);

  @Query(
      "select count(b) > 0 from Budget b where b.userId = :userId and "
          + "((:categoryId is null and b.categoryId is null) or b.categoryId = :categoryId)")
  boolean existsForScope(UUID userId, UUID categoryId);

  @Query("select distinct b.userId from Budget b where b.active = true")
  List<UUID> findUserIdsWithActiveBudgets();
}
