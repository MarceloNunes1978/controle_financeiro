package com.fincontrol.importing;

import com.fincontrol.account.AccountType;
import com.fincontrol.rule.RuleEngine;
import com.fincontrol.shared.text.TextNormalizer;
import com.fincontrol.transaction.TransactionKind;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Decide o tipo (despesa, receita, transferencia interna) de um lancamento importado.
 *
 * <p>Em cartoes, creditos que nao sao pagamento de fatura (estornos, cashback) continuam como
 * DESPESA com valor positivo, abatendo o gasto da categoria em vez de inflar as receitas.
 */
@Component
public class TransactionClassifier {

  private final List<String> internalPatterns;

  public TransactionClassifier(ImportProperties properties) {
    this.internalPatterns =
        properties.internalTransferPatterns().stream().map(TextNormalizer::normalize).toList();
  }

  public TransactionKind classify(
      AccountType accountType,
      BigDecimal amount,
      String description,
      Optional<RuleEngine.Outcome> rule) {
    if (rule.isPresent()) {
      return rule.get().markAsTransfer()
          ? TransactionKind.INTERNAL_TRANSFER
          : baseKind(accountType, amount);
    }
    if (isInternalTransfer(description)) {
      return TransactionKind.INTERNAL_TRANSFER;
    }
    return baseKind(accountType, amount);
  }

  public boolean isInternalTransfer(String description) {
    String normalized = TextNormalizer.normalize(description);
    return internalPatterns.stream().anyMatch(normalized::contains);
  }

  static TransactionKind baseKind(AccountType accountType, BigDecimal amount) {
    if (accountType == AccountType.CREDIT_CARD) {
      return TransactionKind.EXPENSE;
    }
    return TransactionKind.fromAmount(amount);
  }
}
