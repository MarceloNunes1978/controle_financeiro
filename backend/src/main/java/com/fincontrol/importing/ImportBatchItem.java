package com.fincontrol.importing;

import com.fincontrol.transaction.TransactionKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Linha de uma importacao em pre-visualizacao (ainda nao virou transacao). */
@Entity
@Table(name = "import_batch_item")
@Getter
@Setter
@NoArgsConstructor
public class ImportBatchItem {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "batch_id", nullable = false)
  private ImportBatch batch;

  @Column(name = "line_number", nullable = false)
  private int lineNumber;

  @Column(name = "transaction_date")
  private LocalDate transactionDate;

  @Column(name = "competence_date")
  private LocalDate competenceDate;

  private String description;

  @Column(name = "original_description")
  private String originalDescription;

  @Column(precision = 19, scale = 2)
  private BigDecimal amount;

  @Enumerated(EnumType.STRING)
  private TransactionKind kind;

  @Column(name = "category_id")
  private UUID categoryId;

  @JdbcTypeCode(SqlTypes.ARRAY)
  @Column(name = "tag_ids", nullable = false, columnDefinition = "uuid[]")
  private UUID[] tagIds = new UUID[0];

  @Column(name = "installment_number")
  private Short installmentNumber;

  @Column(name = "installment_total")
  private Short installmentTotal;

  @Column(name = "bank_transaction_id")
  private String bankTransactionId;

  @Column(name = "dedup_hash")
  private String dedupHash;

  @Column(nullable = false)
  private boolean duplicate;

  @Column(name = "error_message")
  private String errorMessage;

  public boolean isImportable() {
    return !duplicate && errorMessage == null;
  }
}
