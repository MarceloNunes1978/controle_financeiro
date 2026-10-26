package com.fincontrol.importing.support;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Converte textos monetarios de extratos em {@link BigDecimal}. Aceita "R$ 1.234,56", "-21.00",
 * "1.234,56-" (sinal a direita, comum no Itau) e "(123,45)" (negativo contabil).
 */
public final class AmountParser {

  /** Separador decimal detectado em cada valor (arquivos exportados em pt-BR ou en). */
  public static final String AUTO = "auto";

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
    String separator = AUTO.equals(decimalSeparator) ? detectDecimalSeparator(s) : decimalSeparator;
    if (",".equals(separator)) {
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

  /**
   * Separador decimal de um valor sem sinal: com ponto e virgula, o ultimo e o decimal ("1.234,56",
   * "1,234.56"); com so um deles, e decimal quando seguido de 1 ou 2 digitos no fim ("99,90",
   * "99.9") e milhar quando seguido de 3 ("1.234").
   */
  static String detectDecimalSeparator(String value) {
    int comma = value.lastIndexOf(',');
    int dot = value.lastIndexOf('.');
    if (comma >= 0 && dot >= 0) {
      return comma > dot ? "," : ".";
    }
    int last = Math.max(comma, dot);
    if (last < 0) {
      return ".";
    }
    int decimals = value.length() - last - 1;
    boolean isDecimal = decimals >= 1 && decimals <= 2;
    if (comma >= 0) {
      return isDecimal ? "," : ".";
    }
    return isDecimal ? "." : ",";
  }

  /** Valores numericos de planilhas (double) com arredondamento a centavos. */
  public static BigDecimal fromNumeric(double value) {
    return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
  }
}
