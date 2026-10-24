package com.fincontrol.importing;

import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuracao da importacao, carregada de {@code import-layouts.yml}. */
@ConfigurationProperties(prefix = "app.import")
public record ImportProperties(
    Map<String, Layout> layouts,
    List<String> internalTransferPatterns,
    List<String> transferKeywords,
    Integer transferMatchWindowDays) {

  public ImportProperties {
    layouts = layouts == null ? Map.of() : Map.copyOf(layouts);
    internalTransferPatterns =
        internalTransferPatterns == null ? List.of() : List.copyOf(internalTransferPatterns);
    transferKeywords = transferKeywords == null ? List.of() : List.copyOf(transferKeywords);
    transferMatchWindowDays = transferMatchWindowDays == null ? 3 : transferMatchWindowDays;
  }

  public Layout layout(String id) {
    Layout layout = layouts.get(id);
    if (layout == null) {
      throw new IllegalStateException("Layout de importação não configurado: " + id);
    }
    return layout;
  }

  public enum SignConvention {
    /** O valor ja vem com sinal: negativo = saida. */
    AS_IS,
    /** Positivo = compra/saida (faturas de cartao); o sinal e invertido. */
    INVERTED
  }

  public record Layout(
      String delimiter,
      String encoding,
      List<String> dateFormats,
      String decimalSeparator,
      SignConvention sign,
      Columns columns,
      List<String> skipDescriptions,
      List<String> invoiceDueDateLabels,
      List<String> rejectColumns,
      String rejectMessage) {

    public Layout {
      delimiter = delimiter == null || delimiter.isEmpty() ? "," : delimiter;
      encoding = encoding == null ? "UTF-8" : encoding;
      dateFormats = dateFormats == null ? List.of("dd/MM/yyyy") : List.copyOf(dateFormats);
      decimalSeparator = decimalSeparator == null ? "." : decimalSeparator;
      sign = sign == null ? SignConvention.AS_IS : sign;
      skipDescriptions = skipDescriptions == null ? List.of() : List.copyOf(skipDescriptions);
      invoiceDueDateLabels =
          invoiceDueDateLabels == null ? List.of() : List.copyOf(invoiceDueDateLabels);
      rejectColumns = rejectColumns == null ? List.of() : List.copyOf(rejectColumns);
    }
  }

  public record Columns(
      List<String> date,
      List<String> description,
      List<String> amount,
      List<String> bankId,
      List<String> installment) {

    public Columns {
      date = date == null ? List.of() : List.copyOf(date);
      description = description == null ? List.of() : List.copyOf(description);
      amount = amount == null ? List.of() : List.copyOf(amount);
      bankId = bankId == null ? List.of() : List.copyOf(bankId);
      installment = installment == null ? List.of() : List.copyOf(installment);
    }
  }
}
