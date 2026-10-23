package com.fincontrol.transaction;

import com.fincontrol.account.Account;
import com.fincontrol.category.Category;
import com.fincontrol.tag.Tag;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "transaction")
@Getter
@Setter
@NoArgsConstructor
public class Transaction {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "account_id", nullable = false)
  private Account account;

  @Column(name = "import_batch_id")
  private UUID importBatchId;

  @Column(name = "transaction_date", nullable = false)
  private LocalDate transactionDate;

  /** Mes de referencia para relatorios e orcamentos (vencimento da fatura, no caso de cartoes). */
  @Column(name = "competence_date", nullable = false)
  private LocalDate competenceDate;

  @Column(nullable = false)
  private String description;

  @Column(name = "original_description")
  private String originalDescription;

  /** Com sinal: negativo = saida, positivo = entrada. */
  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private TransactionKind kind;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "category_id")
  private Category category;

  @ManyToMany
  @JoinTable(
      name = "transaction_tag",
      joinColumns = @JoinColumn(name = "transaction_id"),
      inverseJoinColumns = @JoinColumn(name = "tag_id"))
  private Set<Tag> tags = new HashSet<>();

  @Column(name = "installment_number")
  private Short installmentNumber;

  @Column(name = "installment_total")
  private Short installmentTotal;

  @Column(name = "bank_transaction_id")
  private String bankTransactionId;

  @Column(name = "dedup_hash")
  private String dedupHash;

  @Column(name = "transfer_pair_id")
  private UUID transferPairId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private TransactionSource source;

  private String notes;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.now();

  @PreUpdate
  void touch() {
    updatedAt = Instant.now();
  }
}
