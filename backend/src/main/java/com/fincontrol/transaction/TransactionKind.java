package com.fincontrol.transaction;

import java.math.BigDecimal;

public enum TransactionKind {
  EXPENSE,
  INCOME,
  /**
   * Pagamento de fatura, transferencia entre contas proprias, aplicacao/resgate: fora dos
   * relatorios.
   */
  INTERNAL_TRANSFER;

  public static TransactionKind fromAmount(BigDecimal amount) {
    return amount.signum() < 0 ? EXPENSE : INCOME;
  }
}
