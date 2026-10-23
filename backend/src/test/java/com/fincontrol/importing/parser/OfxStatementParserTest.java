package com.fincontrol.importing.parser;

import static com.fincontrol.importing.TestLayouts.fixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fincontrol.account.AccountType;
import com.fincontrol.account.Bank;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class OfxStatementParserTest {

  private final OfxStatementParser parser = new OfxStatementParser();

  @Test
  void supportsAnyBankAndAccountTypeForOfx() {
    assertThat(parser.supports(new ParserKey(Bank.ITAU, AccountType.CHECKING, StatementFormat.OFX)))
        .isTrue();
    assertThat(
            parser.supports(
                new ParserKey(Bank.NUBANK, AccountType.CREDIT_CARD, StatementFormat.OFX)))
        .isTrue();
    assertThat(
            parser.supports(new ParserKey(Bank.NUBANK, AccountType.CHECKING, StatementFormat.CSV)))
        .isFalse();
  }

  @Test
  void parsesSgmlOfxInWindows1252() throws Exception {
    ParseResult result = parser.parse(fixture("itau/extrato-conta.ofx"), new ParseContext("x.ofx"));

    assertThat(result.errors()).isEmpty();
    assertThat(result.transactions()).hasSize(6);
    RawTransaction salary = result.transactions().get(3);
    assertThat(salary.description()).isEqualTo("REMUNERAÇÃO/SALÁRIO");
    assertThat(salary.amount()).isEqualByComparingTo("30003.58");
    assertThat(salary.bankId()).isEqualTo("20260408002");
    assertThat(salary.date()).isEqualTo(LocalDate.of(2026, 4, 8));
    // NAME quando nao ha MEMO, e virgula decimal
    RawTransaction light = result.transactions().get(5);
    assertThat(light.description()).isEqualTo("CONTA DE LUZ");
    assertThat(light.amount()).isEqualByComparingTo("-89.90");
  }

  @Test
  void parsesXmlOfxCreditCard() throws Exception {
    ParseResult result =
        parser.parse(fixture("nubank/fatura-cartao.ofx"), new ParseContext("x.ofx"));

    assertThat(result.transactions()).hasSize(3);
    assertThat(result.transactions().get(0).amount()).isEqualByComparingTo("-54.90");
    assertThat(result.transactions().get(1).description())
        .isEqualTo("Loja de Eletrônicos & Cia - Parcela 2/6");
    assertThat(result.transactions().get(2).amount()).isEqualByComparingTo("1234.56");
  }

  @Test
  void invalidTransactionsBecomeLineErrors() throws Exception {
    String ofx =
        "<OFX><STMTTRN><DTPOSTED>20260101<TRNAMT>-1.00<MEMO>OK</STMTTRN>"
            + "<STMTTRN><DTPOSTED>xx<TRNAMT>-1.00<MEMO>RUIM</STMTTRN></OFX>";
    ParseResult result =
        parser.parse(
            new ByteArrayInputStream(ofx.getBytes(StandardCharsets.UTF_8)),
            new ParseContext("x.ofx"));

    assertThat(result.transactions()).hasSize(1);
    assertThat(result.errors()).hasSize(1);
  }

  @Test
  void rejectsNonOfx() {
    var in = new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8));
    assertThatThrownBy(() -> parser.parse(in, new ParseContext("x.ofx")))
        .isInstanceOf(UnsupportedLayoutException.class);
  }
}
