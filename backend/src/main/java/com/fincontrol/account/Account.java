package com.fincontrol.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "account")
@Getter
@Setter
@NoArgsConstructor
public class Account {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private AccountType type;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Bank bank;

  @Column(nullable = false)
  private String nickname;

  /** Conta corrente do banco que emitiu o cartao (so para cartoes). */
  @Column(name = "parent_account_id")
  private UUID parentAccountId;

  private String branch;

  @Column(name = "account_number")
  private String accountNumber;

  @Column(name = "card_last_digits")
  private String cardLastDigits;

  @Column(name = "closing_day")
  private Short closingDay;

  @Column(name = "due_day")
  private Short dueDay;

  @Column(nullable = false)
  private boolean active = true;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.now();

  @PreUpdate
  void touch() {
    updatedAt = Instant.now();
  }

  public boolean isCreditCard() {
    return type == AccountType.CREDIT_CARD;
  }

  /**
   * Data de competencia de um lancamento: para cartoes, a data de vencimento da fatura em que a
   * compra cai; para contas correntes, a propria data.
   */
  public LocalDate competenceDateFor(LocalDate transactionDate) {
    if (!isCreditCard() || closingDay == null || dueDay == null) {
      return transactionDate;
    }
    return InvoiceCalendar.dueDateFor(transactionDate, closingDay, dueDay);
  }
}
