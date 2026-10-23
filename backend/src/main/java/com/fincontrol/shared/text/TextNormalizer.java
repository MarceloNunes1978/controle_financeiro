package com.fincontrol.shared.text;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Normalizacao para comparacoes tolerantes: sem acentos, minusculas, espacos colapsados. */
public final class TextNormalizer {

  private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
  private static final Pattern SPACES = Pattern.compile("\\s+");

  private TextNormalizer() {}

  public static String normalize(String text) {
    if (text == null) {
      return "";
    }
    String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
    String plain = DIACRITICS.matcher(decomposed).replaceAll("");
    return SPACES.matcher(plain.toLowerCase(Locale.ROOT)).replaceAll(" ").trim();
  }

  /** Colapsa espacos (inclusive NBSP) mantendo caixa e acentos, para exibicao. */
  public static String collapseSpaces(String text) {
    if (text == null) {
      return "";
    }
    return SPACES.matcher(text.replace(' ', ' ')).replaceAll(" ").trim();
  }
}
