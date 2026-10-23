package com.fincontrol.importing.parser;

import com.fincontrol.account.AccountType;
import com.fincontrol.account.Bank;
import com.fincontrol.importing.ImportProperties;
import org.springframework.stereotype.Component;

/** Extrato de conta corrente Itau exportado em XLS/XLSX. */
@Component
public class ItauAccountSpreadsheetParser extends LayoutSpreadsheetParser {

  public ItauAccountSpreadsheetParser(ImportProperties properties) {
    super(properties, "itau-account-xls");
  }

  @Override
  public boolean supports(ParserKey key) {
    return key.bank() == Bank.ITAU
        && key.accountType() == AccountType.CHECKING
        && isSpreadsheet(key.format());
  }
}
