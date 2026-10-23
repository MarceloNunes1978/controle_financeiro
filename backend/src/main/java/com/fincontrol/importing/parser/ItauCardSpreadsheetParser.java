package com.fincontrol.importing.parser;

import com.fincontrol.account.AccountType;
import com.fincontrol.account.Bank;
import com.fincontrol.importing.ImportProperties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Fatura de cartao Itau exportada em XLS/XLSX (inclusive a planilha "Fatura Paga"). */
@Component
public class ItauCardSpreadsheetParser extends LayoutSpreadsheetParser {

  /**
   * Na planilha o lancamento tem largura fixa: estabelecimento (22 colunas, completado com
   * espacos), cidade (13) e pais (2), separados por um espaco. O CSV da mesma fatura traz so o
   * estabelecimento.
   */
  private static final Pattern MERCHANT_CITY_COUNTRY =
      Pattern.compile("^(.{22}) .{13} [A-Za-z]{2}$");

  public ItauCardSpreadsheetParser(ImportProperties properties) {
    super(properties, "itau-card-xls");
  }

  @Override
  public boolean supports(ParserKey key) {
    return key.bank() == Bank.ITAU
        && key.accountType() == AccountType.CREDIT_CARD
        && isSpreadsheet(key.format());
  }

  @Override
  protected String cleanDescription(String description) {
    Matcher m = MERCHANT_CITY_COUNTRY.matcher(description);
    return m.matches() ? m.group(1).trim() : description;
  }
}
