package com.fincontrol.rule;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassificationRuleRepository extends JpaRepository<ClassificationRule, UUID> {

  @EntityGraph(attributePaths = "tags")
  List<ClassificationRule> findByUserIdOrderByPriorityAscCreatedAtAsc(UUID userId);

  @EntityGraph(attributePaths = "tags")
  List<ClassificationRule> findByUserIdAndActiveTrueOrderByPriorityAscCreatedAtAsc(UUID userId);

  @EntityGraph(attributePaths = "tags")
  Optional<ClassificationRule> findByIdAndUserId(UUID id, UUID userId);
}
