package com.fincontrol.importing.support;

import com.fincontrol.shared.text.TextNormalizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deixa descricoes de extrato mais legiveis. O texto original e sempre preservado em {@code
 * originalDescription}; este resultado e apenas para exibicao.
 */
public final class DescriptionCleaner {

  /** "Transferência enviada pelo Pix - FULANO - •••.123.456-•• - BANCO (0001) Agência: ..." */
  private static final Pattern NUBANK_TRANSFER =
      Pattern.compile(
          "^(Transfer[eê]ncia (?:enviada|recebida)(?: pelo Pix)?)\\s*-\\s*([^-]+?)\\s*-.*$",
          Pattern.CASE_INSENSITIVE);

  private DescriptionCleaner() {}

  public static String clean(String description) {
    String collapsed = TextNormalizer.collapseSpaces(description);
    Matcher m = NUBANK_TRANSFER.matcher(collapsed);
    if (m.matches()) {
      return truncate(m.group(1) + " - " + m.group(2).trim(), 255);
    }
    return truncate(collapsed, 255);
  }

  public static String truncate(String value, int max) {
    return value.length() <= max ? value : value.substring(0, max);
  }
}
