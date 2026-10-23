package com.fincontrol.importing.parser;

import com.fincontrol.importing.ImportProperties;
import com.fincontrol.importing.ImportProperties.Layout;
import com.fincontrol.importing.ImportProperties.SignConvention;
import com.fincontrol.importing.parser.ParseResult.LineError;
import com.fincontrol.importing.support.AmountParser;
import com.fincontrol.importing.support.DateParser;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/**
 * Base para extratos XLS/XLSX. Planilhas de banco costumam ter linhas de cabecalho (nome, agencia,
 * periodo) antes da tabela; por isso a linha de titulos e localizada pelos aliases do layout.
 */
public abstract class LayoutSpreadsheetParser implements StatementParser {

  private static final int HEADER_SEARCH_ROWS = 40;
  private static final Set<StatementFormat> FORMATS =
      Set.of(StatementFormat.XLS, StatementFormat.XLSX);
  private static final Pattern INSTALLMENT =
      Pattern.compile("(\\d{1,2})\\s*(?:/|de)\\s*(\\d{1,2})", Pattern.CASE_INSENSITIVE);

  private final ImportProperties properties;
  private final String layoutId;
  private final DataFormatter formatter = new DataFormatter(java.util.Locale.of("pt", "BR"));

  protected LayoutSpreadsheetParser(ImportProperties properties, String layoutId) {
    this.properties = properties;
    this.layoutId = layoutId;
  }

  protected static boolean isSpreadsheet(StatementFormat format) {
    return FORMATS.contains(format);
  }

  @Override
  public ParseResult parse(InputStream input, ParseContext context) throws IOException {
    Layout layout = properties.layout(layoutId);
    DateParser dates = new DateParser(layout.dateFormats());
    List<RawTransaction> transactions = new ArrayList<>();
    List<LineError> errors = new ArrayList<>();
    LocalDate invoiceDueDate;

    try (Workbook workbook = WorkbookFactory.create(input)) {
      Sheet sheet = workbook.getSheetAt(0);
      int headerRow = -1;
      int dateIdx = -1;
      int descIdx = -1;
      int amountIdx = -1;
      for (int r = sheet.getFirstRowNum();
          r <= Math.min(sheet.getLastRowNum(), HEADER_SEARCH_ROWS);
          r++) {
        List<String> cells = texts(sheet.getRow(r));
        dateIdx = ColumnResolver.indexOf(cells, layout.columns().date());
        descIdx = ColumnResolver.indexOf(cells, layout.columns().description());
        amountIdx = ColumnResolver.indexOf(cells, layout.columns().amount());
        if (dateIdx >= 0 && descIdx >= 0 && amountIdx >= 0) {
          headerRow = r;
          break;
        }
      }
      if (headerRow < 0) {
        throw new UnsupportedLayoutException(
            "Não encontramos a tabela de lançamentos (colunas data, lançamento e valor) na planilha.");
      }
      int installmentIdx =
          ColumnResolver.indexOf(texts(sheet.getRow(headerRow)), layout.columns().installment());
      invoiceDueDate = invoiceDueDate(sheet, headerRow, layout, dates);

      for (int r = headerRow + 1; r <= sheet.getLastRowNum(); r++) {
        Row row = sheet.getRow(r);
        if (row == null) {
          continue;
        }
        int line = r + 1;
        String description = cleanDescription(text(row.getCell(descIdx))).trim();
        LocalDate date = dateOf(row.getCell(dateIdx), dates);
        // Linhas sem data valida sao titulos de secao, totais ou rodapes: ignoradas.
        if (date == null
            || description.isBlank()
            || LayoutCsvParser.shouldSkip(layout, description)) {
          continue;
        }
        try {
          BigDecimal amount = amountOf(row.getCell(amountIdx), layout.decimalSeparator());
          if (layout.sign() == SignConvention.INVERTED) {
            amount = amount.negate();
          }
          if (installmentIdx >= 0) {
            description = withInstallment(description, text(row.getCell(installmentIdx)));
          }
          transactions.add(new RawTransaction(line, date, description, amount, null));
        } catch (IllegalArgumentException e) {
          errors.add(new LineError(line, String.join(" | ", texts(row)), e.getMessage()));
        }
      }
    }
    return new ParseResult(List.copyOf(transactions), List.copyOf(errors), invoiceDueDate);
  }

  /** Ajuste da descricao especifico do banco (ex.: remover cidade/pais). Padrao: sem alteracao. */
  protected String cleanDescription(String description) {
    return description;
  }

  /**
   * Parcela vinda em coluna propria ("02/10" ou "2 de 10"): anexada a descricao no formato que o
   * {@code InstallmentExtractor} reconhece.
   */
  static String withInstallment(String description, String installment) {
    Matcher m = INSTALLMENT.matcher(installment == null ? "" : installment);
    return m.find()
        ? description + " - Parcela " + Integer.parseInt(m.group(1)) + "/" + m.group(2)
        : description;
  }

  /**
   * Vencimento da fatura no cabecalho da planilha: a celula com um dos rotulos do layout e a data
   * logo abaixo (ou ao lado).
   */
  private LocalDate invoiceDueDate(Sheet sheet, int headerRow, Layout layout, DateParser dates) {
    if (layout.invoiceDueDateLabels().isEmpty()) {
      return null;
    }
    for (int r = sheet.getFirstRowNum(); r < headerRow; r++) {
      Row row = sheet.getRow(r);
      int c = ColumnResolver.indexOf(texts(row), layout.invoiceDueDateLabels());
      if (c < 0) {
        continue;
      }
      Row below = sheet.getRow(r + 1);
      LocalDate date = below == null ? null : dateOf(below.getCell(c), dates);
      return date != null ? date : dateOf(row.getCell(c + 1), dates);
    }
    return null;
  }

  private LocalDate dateOf(Cell cell, DateParser dates) {
    if (cell == null) {
      return null;
    }
    if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
      return cell.getLocalDateTimeCellValue().toLocalDate();
    }
    String value = text(cell).trim();
    if (value.isEmpty()) {
      return null;
    }
    try {
      return dates.parse(value);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private BigDecimal amountOf(Cell cell, String decimalSeparator) {
    if (cell == null) {
      throw new IllegalArgumentException("valor vazio");
    }
    if (cell.getCellType() == CellType.NUMERIC) {
      return AmountParser.fromNumeric(cell.getNumericCellValue());
    }
    if (cell.getCellType() == CellType.FORMULA
        && cell.getCachedFormulaResultType() == CellType.NUMERIC) {
      return AmountParser.fromNumeric(cell.getNumericCellValue());
    }
    return AmountParser.parse(text(cell), decimalSeparator);
  }

  private List<String> texts(Row row) {
    List<String> values = new ArrayList<>();
    if (row == null) {
      return values;
    }
    for (int c = 0; c < Math.max(row.getLastCellNum(), 0); c++) {
      values.add(text(row.getCell(c)));
    }
    return values;
  }

  private String text(Cell cell) {
    return cell == null ? "" : formatter.formatCellValue(cell);
  }
}
