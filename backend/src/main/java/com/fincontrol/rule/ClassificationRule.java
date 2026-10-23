package com.fincontrol.rule;

import com.fincontrol.tag.Tag;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "classification_rule")
@Getter
@Setter
@NoArgsConstructor
public class ClassificationRule {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Column(nullable = false)
  private String pattern;

  @Enumerated(EnumType.STRING)
  @Column(name = "match_type", nullable = false)
  private RuleMatchType matchType = RuleMatchType.CONTAINS;

  /** Opcional: restringe a regra a uma conta. */
  @Column(name = "account_id")
  private UUID accountId;

  /** Menor valor = maior prioridade. */
  @Column(nullable = false)
  private int priority = 100;

  @Column(name = "category_id")
  private UUID categoryId;

  @ManyToMany
  @JoinTable(
      name = "rule_tag",
      joinColumns = @JoinColumn(name = "rule_id"),
      inverseJoinColumns = @JoinColumn(name = "tag_id"))
  private Set<Tag> tags = new HashSet<>();

  @Column(name = "mark_as_transfer", nullable = false)
  private boolean markAsTransfer;

  @Column(nullable = false)
  private boolean active = true;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();
}
