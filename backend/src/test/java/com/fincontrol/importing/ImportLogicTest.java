package com.fincontrol.importing;

import static org.assertj.core.api.Assertions.assertThat;

import com.fincontrol.account.Account;
import com.fincontrol.account.AccountType;
import com.fincontrol.rule.ClassificationRule;
import com.fincontrol.rule.RuleEngine;
import com.fincontrol.rule.RuleMatchType;
import com.fincontrol.transaction.TransactionKind;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ImportLogicTest {

  private final TransactionClassifier classifier = new TransactionClassifier(TestLayouts.load());

  @Test
  void classifiesByAccountTypeAndSign() {
    assertThat(classify(AccountType.CHECKING, "-10", "Compra no débito - PADARIA"))
        .isEqualTo(TransactionKind.EXPENSE);
    assertThat(classify(AccountType.CHECKING, "10", "Transferência recebida pelo Pix - X"))
        .isEqualTo(TransactionKind.INCOME);
    // estorno no cartao abate a despesa em vez de virar receita
    assertThat(classify(AccountType.CREDIT_CARD, "56.50", "ESTORNO DE ANUIDADE DIF"))
        .isEqualTo(TransactionKind.EXPENSE);
  }

  @Test
  void detectsInternalTransfers() {
    assertThat(classify(AccountType.CREDIT_CARD, "5131.59", "PAGAMENTO EFETUADO"))
        .isEqualTo(TransactionKind.INTERNAL_TRANSFER);
    assertThat(classify(AccountType.CHECKING, "-4520.76", "Pagamento de fatura"))
        .isEqualTo(TransactionKind.INTERNAL_TRANSFER);
    assertThat(classify(AccountType.CHECKING, "-200", "Aplicação RDB"))
        .isEqualTo(TransactionKind.INTERNAL_TRANSFER);
    assertThat(classify(AccountType.CHECKING, "-16545.44", "APL APLIC AUT MAIS"))
        .isEqualTo(TransactionKind.INTERNAL_TRANSFER);
  }

  @Test
  void userRuleOverridesBuiltInPatterns() {
    ClassificationRule rule = new ClassificationRule();
    rule.setId(UUID.randomUUID());
    rule.setPattern("pagamento de fatura");
    rule.setMatchType(RuleMatchType.CONTAINS);
    rule.setCategoryId(UUID.randomUUID());
    Optional<RuleEngine.Outcome> outcome =
        RuleEngine.of(List.of(rule)).match(UUID.randomUUID(), "Pagamento de fatura");

    assertThat(
            classifier.classify(
                AccountType.CHECKING, new BigDecimal("-10"), "Pagamento de fatura", outcome))
        .isEqualTo(TransactionKind.EXPENSE);
  }

  @Test
  void competenceDateForCards() {
    Account card = new Account();
    card.setType(AccountType.CREDIT_CARD);
    card.setClosingDay((short) 4);
    card.setDueDay((short) 11);
    LocalDate purchase = LocalDate.of(2024, 9, 16);

    // com vencimento conhecido, toda a fatura cai nele
    assertThat(ImportService.competenceDate(card, purchase, LocalDate.of(2025, 6, 11), (short) 9))
        .isEqualTo(LocalDate.of(2025, 6, 11));
    // sem vencimento, a parcela 9 cai 8 faturas apos a primeira (out/24 -> jun/25)
    assertThat(ImportService.competenceDate(card, purchase, null, (short) 9))
        .isEqualTo(LocalDate.of(2025, 6, 11));
    assertThat(ImportService.competenceDate(card, purchase, null, null))
        .isEqualTo(LocalDate.of(2024, 10, 11));

    Account checking = new Account();
    checking.setType(AccountType.CHECKING);
    assertThat(ImportService.competenceDate(checking, purchase, LocalDate.of(2025, 6, 11), null))
        .isEqualTo(purchase);
  }

  @Test
  void extractsInvoiceDateFromFileName() {
    assertThat(ImportService.dateFromFileName("fatura-20250611.csv"))
        .isEqualTo(LocalDate.of(2025, 6, 11));
    assertThat(ImportService.dateFromFileName("Nubank_2026-05-10.csv"))
        .isEqualTo(LocalDate.of(2026, 5, 10));
    assertThat(ImportService.dateFromFileName("NU_48416097_01ABR2026_30ABR2026.csv")).isNull();
    assertThat(ImportService.dateFromFileName("fatura-20251399.csv")).isNull();
  }

  @Test
  void sanitizesFileNames() {
    assertThat(ImportService.sanitizeFileName("C:\\Users\\x\\fatura.csv")).isEqualTo("fatura.csv");
    assertThat(ImportService.sanitizeFileName("../../etc/passwd")).isEqualTo("passwd");
    assertThat(ImportService.sanitizeFileName(null)).isEqualTo("extrato");
  }

  @Test
  void nameTokensUseFirstName() {
    assertThat(TransferMatcher.nameTokens("Marcelo da Silva Nunes")).containsExactly("marcelo");
    assertThat(TransferMatcher.nameTokens("Jô")).isEmpty();
  }

  @Test
  void sameMerchantComparesTheStartOfDescriptions() {
    // CSV x XLSX da mesma fatura do Itau
    assertThat(ImportService.sameMerchant("ConectC*MarceloNun", "Conectc*marcelonun")).isTrue();
    assertThat(
            ImportService.sameMerchant(
                "ESTORNO DE ANUIDADE DIF", "Estorno De Anuidade Diferenciada"))
        .isTrue();
    assertThat(ImportService.sameMerchant("ESTACIONAMENTO EXEMPL", "Estacionamento Exemplo"))
        .isTrue();
    assertThat(ImportService.sameMerchant("TRABALHO", "Trabalho")).isTrue();
    assertThat(ImportService.sameMerchant("POSTO EXEMPLO", "PADARIA EXEMPLO")).isFalse();
    assertThat(ImportService.sameMerchant("", "PADARIA")).isFalse();
  }

  private TransactionKind classify(AccountType type, String amount, String description) {
    return classifier.classify(type, new BigDecimal(amount), description, Optional.empty());
  }
}
