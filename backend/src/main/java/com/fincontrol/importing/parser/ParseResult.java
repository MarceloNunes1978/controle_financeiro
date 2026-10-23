package com.fincontrol.importing.parser;

import java.time.LocalDate;
import java.util.List;

/**
 * Resultado do parse: lancamentos validos, linhas com erro e, quando o arquivo informa, a data de
 * vencimento da fatura.
 */
public record ParseResult(
    List<RawTransaction> transactions, List<LineError> errors, LocalDate invoiceDueDate) {

  public record LineError(int lineNumber, String content, String message) {}

  public static ParseResult of(List<RawTransaction> transactions, List<LineError> errors) {
    return new ParseResult(List.copyOf(transactions), List.copyOf(errors), null);
  }
}
