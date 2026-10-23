package com.fincontrol.importing.parser;

import com.fincontrol.account.AccountType;
import com.fincontrol.account.Bank;
import com.fincontrol.importing.ImportProperties;
import org.springframework.stereotype.Component;

/**
 * Fatura do cartao Itau em CSV: {@code data,lançamento,valor} (positivo = compra). Parcelas vem
 * coladas ao fim da descricao e a data e a da compra original.
 */
@Component
public class ItauCardCsvParser extends LayoutCsvParser {

  private static final ParserKey KEY =
      new ParserKey(Bank.ITAU, AccountType.CREDIT_CARD, StatementFormat.CSV);

  public ItauCardCsvParser(ImportProperties properties) {
    super(properties, "itau-card-csv");
  }

  @Override
  public boolean supports(ParserKey key) {
    return KEY.equals(key);
  }
}
