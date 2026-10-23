package com.fincontrol.importing.parser;

import com.fincontrol.account.AccountType;
import com.fincontrol.account.Bank;
import com.fincontrol.importing.ImportProperties;
import org.springframework.stereotype.Component;

/** Extrato da conta Nubank em CSV: {@code Data,Valor,Identificador,Descrição}. */
@Component
public class NubankAccountCsvParser extends LayoutCsvParser {

  private static final ParserKey KEY =
      new ParserKey(Bank.NUBANK, AccountType.CHECKING, StatementFormat.CSV);

  public NubankAccountCsvParser(ImportProperties properties) {
    super(properties, "nubank-account-csv");
  }

  @Override
  public boolean supports(ParserKey key) {
    return KEY.equals(key);
  }
}
