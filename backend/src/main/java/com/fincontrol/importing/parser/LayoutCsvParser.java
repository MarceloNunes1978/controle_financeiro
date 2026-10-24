package com.fincontrol.importing.parser;

import com.fincontrol.importing.ImportProperties;
import com.fincontrol.importing.ImportProperties.Layout;
import com.fincontrol.importing.ImportProperties.SignConvention;
import com.fincontrol.importing.parser.ParseResult.LineError;
import com.fincontrol.importing.support.AmountParser;
import com.fincontrol.importing.support.DateParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/**
 * Base para extratos CSV cujo mapeamento de colunas vem de {@code import-layouts.yml}. As
 * subclasses so declaram qual layout usam e quais combinacoes suportam.
 */
public abstract class LayoutCsvParser implements StatementParser {

  private final ImportProperties properties;
  private final String layoutId;

  protected LayoutCsvParser(ImportProperties properties, String layoutId) {
    this.properties = properties;
    this.layoutId = layoutId;
  }

  @Override
  public ParseResult parse(InputStream input, ParseContext context) throws IOException {
    Layout layout = properties.layout(layoutId);
    DateParser dates = new DateParser(layout.dateFormats());
    CSVFormat format =
        CSVFormat.Builder.create()
            .setDelimiter(layout.delimiter())
            .setIgnoreEmptyLines(true)
            .setTrim(true)
            .get();

    List<RawTransaction> transactions = new ArrayList<>();
    List<LineError> errors = new ArrayList<>();
    try (Reader reader = new InputStreamReader(input, Charset.forName(layout.encoding()));
        CSVParser parser = CSVParser.builder().setReader(reader).setFormat(format).get()) {
      Iterator<CSVRecord> records = parser.iterator();
      if (!records.hasNext()) {
        return ParseResult.of(transactions, errors);
      }
      List<String> headers = records.next().toList();
      // Arquivo de outro modelo com colunas parecidas (ex.: extrato da conta no lugar da fatura):
      // aceitar inverteria os sinais e geraria valores errados.
      if (!layout.rejectColumns().isEmpty()
          && ColumnResolver.indexOf(headers, layout.rejectColumns()) >= 0) {
        throw new UnsupportedLayoutException(
            layout.rejectMessage() != null
                ? layout.rejectMessage()
                : "Este arquivo não corresponde ao tipo de conta selecionado.");
      }
      int dateIdx = ColumnResolver.indexOf(headers, layout.columns().date());
      int descIdx = ColumnResolver.indexOf(headers, layout.columns().description());
      int amountIdx = ColumnResolver.indexOf(headers, layout.columns().amount());
      int idIdx = ColumnResolver.indexOf(headers, layout.columns().bankId());
      if (dateIdx < 0 || descIdx < 0 || amountIdx < 0) {
        throw new UnsupportedLayoutException(
            "Cabeçalho não reconhecido ("
                + String.join(", ", headers.stream().map(ColumnResolver::clean).toList())
                + "). Verifique se o arquivo corresponde ao banco e tipo de conta selecionados.");
      }

      int line = 0;
      for (CSVRecord record : (Iterable<CSVRecord>) () -> records) {
        line++;
        if (isBlank(record)) {
          continue;
        }
        try {
          String description = get(record, descIdx);
          if (description.isBlank()) {
            throw new IllegalArgumentException("descrição vazia");
          }
          if (shouldSkip(layout, description)) {
            continue;
          }
          LocalDate date = dates.parse(get(record, dateIdx));
          BigDecimal amount = AmountParser.parse(get(record, amountIdx), layout.decimalSeparator());
          if (layout.sign() == SignConvention.INVERTED) {
            amount = amount.negate();
          }
          String bankId = idIdx >= 0 ? emptyToNull(get(record, idIdx)) : null;
          transactions.add(new RawTransaction(line, date, description, amount, bankId));
        } catch (IllegalArgumentException e) {
          errors.add(new LineError(line, join(record), e.getMessage()));
        }
      }
    }
    return ParseResult.of(transactions, errors);
  }

  static boolean shouldSkip(Layout layout, String description) {
    String upper = description.trim().toUpperCase();
    return layout.skipDescriptions().stream().anyMatch(s -> upper.startsWith(s.toUpperCase()));
  }

  private static String get(CSVRecord record, int index) {
    return index < record.size() ? record.get(index).trim() : "";
  }

  private static boolean isBlank(CSVRecord record) {
    return StreamSupport.stream(record.spliterator(), false).allMatch(String::isBlank);
  }

  private static String join(CSVRecord record) {
    return StreamSupport.stream(record.spliterator(), false).collect(Collectors.joining(","));
  }

  private static String emptyToNull(String value) {
    return value == null || value.isBlank() ? null : value;
  }
}
