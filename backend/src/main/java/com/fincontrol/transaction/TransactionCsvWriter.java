package com.fincontrol.transaction;

import com.fincontrol.transaction.TransactionDtos.TagRef;
import com.fincontrol.transaction.TransactionDtos.TransactionResponse;
import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Component;

/**
 * Exporta transacoes em CSV amigavel ao Excel pt-BR: separador ";", decimal com virgula, datas
 * dd/MM/yyyy e BOM UTF-8 (escrito pelo controller).
 */
@Component
public class TransactionCsvWriter {

  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final String[] HEADER = {
    "Data",
    "Competência",
    "Conta",
    "Descrição",
    "Valor",
    "Tipo",
    "Categoria",
    "Tags",
    "Parcela",
    "Observações"
  };

  public void write(List<TransactionResponse> rows, Writer out) throws IOException {
    CSVFormat format = CSVFormat.Builder.create().setDelimiter(';').setHeader(HEADER).get();
    try (CSVPrinter printer = new CSVPrinter(out, format)) {
      for (TransactionResponse t : rows) {
        printer.printRecord(
            DATE.format(t.transactionDate()),
            DATE.format(t.competenceDate()),
            t.accountNickname(),
            t.description(),
            formatAmount(t.amount()),
            kindLabel(t.kind()),
            t.category() != null ? t.category().name() : "",
            t.tags().stream().map(TagRef::name).collect(Collectors.joining(", ")),
            t.installmentNumber() != null ? t.installmentNumber() + "/" + t.installmentTotal() : "",
            t.notes() != null ? t.notes() : "");
      }
    }
  }

  static String formatAmount(BigDecimal amount) {
    return amount.setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString().replace('.', ',');
  }

  static String kindLabel(TransactionKind kind) {
    return switch (kind) {
      case EXPENSE -> "Despesa";
      case INCOME -> "Receita";
      case INTERNAL_TRANSFER -> "Transferência interna";
    };
  }
}
