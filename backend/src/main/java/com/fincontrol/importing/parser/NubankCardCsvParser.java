package com.fincontrol.importing.parser;

import com.fincontrol.account.AccountType;
import com.fincontrol.account.Bank;
import com.fincontrol.importing.ImportProperties;
import org.springframework.stereotype.Component;

/** Fatura do cartao Nubank em CSV: {@code date,title,amount} (positivo = compra). */
@Component
public class NubankCardCsvParser extends LayoutCsvParser {

  private static final ParserKey KEY =
      new ParserKey(Bank.NUBANK, AccountType.CREDIT_CARD, StatementFormat.CSV);

  public NubankCardCsvParser(ImportProperties properties) {
    super(properties, "nubank-card-csv");
  }

  @Override
  public boolean supports(ParserKey key) {
    return KEY.equals(key);
  }
}
