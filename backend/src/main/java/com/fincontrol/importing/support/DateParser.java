package com.fincontrol.importing.support;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;

/** Tenta cada formato configurado, em ordem. */
public final class DateParser {

  private final List<DateTimeFormatter> formatters;

  public DateParser(List<String> patterns) {
    this.formatters =
        patterns.stream()
            .map(p -> DateTimeFormatter.ofPattern(p.replace("yyyy", "uuuu").replace("yy", "uu")))
            .map(f -> f.withResolverStyle(ResolverStyle.STRICT))
            .toList();
  }

  public LocalDate parse(String raw) {
    String value = raw == null ? "" : raw.trim();
    for (DateTimeFormatter formatter : formatters) {
      try {
        LocalDate date = LocalDate.parse(value, formatter);
        // "yy" interpreta 26 como 2026; protege contra anos absurdos
        if (date.getYear() < 1990 || date.getYear() > 2100) {
          continue;
        }
        return date;
      } catch (DateTimeParseException ignored) {
        // tenta o proximo formato
      }
    }
    throw new IllegalArgumentException("data inválida: " + raw);
  }
}
