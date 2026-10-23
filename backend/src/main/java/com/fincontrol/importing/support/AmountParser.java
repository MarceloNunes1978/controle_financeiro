package com.fincontrol.importing.support;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Converte textos monetarios de extratos em {@link BigDecimal}. Aceita "R$ 1.234,56", "-21.00",
 * "1.234,56-" (sinal a direita, comum no Itau) e "(123,45)" (negativo contabil).
 */
public final class AmountParser {

  private AmountParser() {}

  public static BigDecimal parse(String raw, String decimalSeparator) {
    if (raw == null || raw.isBlank()) {
      throw new IllegalArgumentException("valor vazio");
    }
    String s = raw.trim().replace("R$", "").replace(" ", "").replace(" ", "");
    boolean negative = false;
    if (s.startsWith("(") && s.endsWith(")")) {
      negative = true;
      s = s.substring(1, s.length() - 1);
    }
    if (s.endsWith("-")) {
      negative = !negative;
      s = s.substring(0, s.length() - 1);
    }
    if (s.startsWith("-")) {
      negative = !negative;
      s = s.substring(1);
    } else if (s.startsWith("+")) {
      s = s.substring(1);
    }
    if (",".equals(decimalSeparator)) {
      s = s.replace(".", "").replace(',', '.');
    } else {
      s = s.replace(",", "");
    }
    if (!s.matches("\\d+(\\.\\d+)?")) {
      throw new IllegalArgumentException("valor inválido: " + raw);
    }
    BigDecimal value = new BigDecimal(s).setScale(2, RoundingMode.HALF_UP);
    return negative ? value.negate() : value;
  }

  /** Valores numericos de planilhas (double) com arredondamento a centavos. */
  public static BigDecimal fromNumeric(double value) {
    return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
  }
}
