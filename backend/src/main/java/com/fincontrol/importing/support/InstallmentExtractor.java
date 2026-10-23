package com.fincontrol.importing.support;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Identifica parcelas em descricoes de fatura de cartao: "ALURA 09/12", "Smiles01/12" (colado, como
 * no CSV do Itau) e "Loja X - Parcela 3/10" (Nubank).
 */
public final class InstallmentExtractor {

  private static final Pattern PARCELA =
      Pattern.compile(
          "^(.*?)\\s*-?\\s*parcela\\s+(\\d{1,2})\\s*/\\s*(\\d{1,2})\\s*$",
          Pattern.CASE_INSENSITIVE);
  private static final Pattern SUFFIX = Pattern.compile("^(.*?)\\s*(\\d{2})/(\\d{2})\\s*$");

  private InstallmentExtractor() {}

  public record Installment(String cleanDescription, short number, short total) {}

  public static Optional<Installment> extract(String description) {
    if (description == null) {
      return Optional.empty();
    }
    Optional<Installment> parcela = match(PARCELA.matcher(description));
    return parcela.isPresent() ? parcela : match(SUFFIX.matcher(description));
  }

  private static Optional<Installment> match(Matcher m) {
    if (!m.matches()) {
      return Optional.empty();
    }
    int number = Integer.parseInt(m.group(2));
    int total = Integer.parseInt(m.group(3));
    String clean = m.group(1).trim();
    if (total < 2 || number < 1 || number > total || clean.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new Installment(clean, (short) number, (short) total));
  }
}
