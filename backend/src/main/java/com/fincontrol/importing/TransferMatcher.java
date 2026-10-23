package com.fincontrol.importing;

import com.fincontrol.shared.text.TextNormalizer;
import com.fincontrol.transaction.Transaction;
import com.fincontrol.transaction.TransactionKind;
import com.fincontrol.transaction.TransactionRepository;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Pareia transferencias entre contas proprias: uma saida numa conta e uma entrada de mesmo valor em
 * outra conta do usuario, em poucos dias. Para evitar falsos positivos (pagar R$ 50 a um amigo e
 * receber R$ 50 de outro), exige que pelo menos um lado tenha cara de transferencia (PIX, TED...) e
 * cite o proprio usuario, ou que os dois ja tenham sido marcados como transferencia interna (ex.:
 * "Pagamento de fatura" na conta e "PAGAMENTO EFETUADO" no cartao).
 */
@Component
public class TransferMatcher {

  private final TransactionRepository repository;
  private final List<String> keywords;
  private final int windowDays;

  public TransferMatcher(TransactionRepository repository, ImportProperties properties) {
    this.repository = repository;
    this.keywords = properties.transferKeywords().stream().map(TextNormalizer::normalize).toList();
    this.windowDays = properties.transferMatchWindowDays();
  }

  /** Pareia as transacoes recem-importadas; devolve quantos pares foram formados. */
  public int pair(UUID userId, String userName, List<Transaction> imported) {
    Set<String> nameTokens = nameTokens(userName);
    Set<UUID> paired = new HashSet<>();
    int pairs = 0;
    for (Transaction tx : imported) {
      if (tx.getTransferPairId() != null || paired.contains(tx.getId())) {
        continue;
      }
      Optional<Transaction> match =
          repository
              .findTransferCandidates(
                  userId,
                  tx.getAccount().getId(),
                  tx.getAmount().negate(),
                  tx.getTransactionDate().minusDays(windowDays),
                  tx.getTransactionDate().plusDays(windowDays))
              .stream()
              .filter(c -> !paired.contains(c.getId()))
              .filter(c -> looksLikeOwnTransfer(tx, c, nameTokens))
              .min(
                  Comparator.comparingLong(
                      c ->
                          Math.abs(
                              c.getTransactionDate().toEpochDay()
                                  - tx.getTransactionDate().toEpochDay())));
      if (match.isPresent()) {
        link(tx, match.get());
        paired.add(tx.getId());
        paired.add(match.get().getId());
        pairs++;
      }
    }
    return pairs;
  }

  boolean looksLikeOwnTransfer(Transaction a, Transaction b, Set<String> nameTokens) {
    if (a.getKind() == TransactionKind.INTERNAL_TRANSFER
        && b.getKind() == TransactionKind.INTERNAL_TRANSFER) {
      return true;
    }
    boolean keyword = hasKeyword(a) || hasKeyword(b);
    boolean mentionsUser = mentions(a, nameTokens) || mentions(b, nameTokens);
    return keyword && mentionsUser;
  }

  private boolean hasKeyword(Transaction t) {
    String text = TextNormalizer.normalize(t.getOriginalDescription() + " " + t.getDescription());
    return keywords.stream().anyMatch(text::contains);
  }

  private static boolean mentions(Transaction t, Set<String> nameTokens) {
    if (nameTokens.isEmpty()) {
      return false;
    }
    String text = TextNormalizer.normalize(t.getOriginalDescription() + " " + t.getDescription());
    return nameTokens.stream().anyMatch(text::contains);
  }

  /** Primeiro nome (bancos costumam truncar: "PIX TRANSF Marcelo08/04"). */
  static Set<String> nameTokens(String userName) {
    return Arrays.stream(TextNormalizer.normalize(userName).split(" "))
        .filter(t -> t.length() >= 3)
        .limit(1)
        .collect(java.util.stream.Collectors.toSet());
  }

  private static void link(Transaction a, Transaction b) {
    for (Transaction t : List.of(a, b)) {
      t.setKind(TransactionKind.INTERNAL_TRANSFER);
      t.setCategory(null);
    }
    a.setTransferPairId(b.getId());
    b.setTransferPairId(a.getId());
  }
}
