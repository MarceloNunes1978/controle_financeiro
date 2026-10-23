package com.fincontrol.importing.support;

import com.fincontrol.shared.text.TextNormalizer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

/**
 * Hash de deduplicacao: conta + data + valor + descricao normalizada + id do banco + ocorrencia.
 *
 * <p>O indice de ocorrencia diferencia lancamentos legitimamente identicos no mesmo arquivo (ex.:
 * duas corridas de mesmo valor no mesmo dia). Reimportar o mesmo arquivo gera os mesmos indices e,
 * portanto, os mesmos hashes. Uma instancia deve ser usada por arquivo.
 */
public final class DedupHasher {

  private final UUID accountId;
  private final Map<String, Integer> occurrences = new HashMap<>();

  public DedupHasher(UUID accountId) {
    this.accountId = accountId;
  }

  public String next(LocalDate date, BigDecimal amount, String description, String bankId) {
    String base =
        String.join(
            "|",
            accountId.toString(),
            date.toString(),
            amount.stripTrailingZeros().toPlainString(),
            TextNormalizer.normalize(description),
            bankId == null ? "" : bankId.trim());
    int occurrence = occurrences.merge(base, 1, Integer::sum) - 1;
    return sha256(base + "|" + occurrence);
  }

  private static String sha256(String value) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
