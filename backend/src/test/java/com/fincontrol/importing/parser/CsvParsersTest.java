package com.fincontrol.importing.parser;

import static com.fincontrol.importing.TestLayouts.fixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fincontrol.account.AccountType;
import com.fincontrol.account.Bank;
import com.fincontrol.importing.ImportProperties;
import com.fincontrol.importing.TestLayouts;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CsvParsersTest {

  private final ImportProperties props = TestLayouts.load();
  private final ParseContext ctx = new ParseContext("arquivo.csv");

  @Test
  void nubankAccountCsv() throws Exception {
    NubankAccountCsvParser parser = new NubankAccountCsvParser(props);
    assertThat(
            parser.supports(new ParserKey(Bank.NUBANK, AccountType.CHECKING, StatementFormat.CSV)))
        .isTrue();
    assertThat(parser.supports(new ParserKey(Bank.ITAU, AccountType.CHECKING, StatementFormat.CSV)))
        .isFalse();

    ParseResult result = parser.parse(fixture("nubank/conta-2026-04.csv"), ctx);

    assertThat(result.errors()).isEmpty();
    assertThat(result.transactions()).hasSize(10);
    RawTransaction first = result.transactions().getFirst();
    assertThat(first.date()).isEqualTo(LocalDate.of(2026, 4, 3));
    assertThat(first.amount()).isEqualByComparingTo("-21.00");
    assertThat(first.bankId()).isEqualTo("6a0f0000-0000-4000-8000-000000000001");
    assertThat(result.transactions().get(2).amount()).isEqualByComparingTo("7000.00");
    assertThat(result.transactions().get(1).description())
        .isEqualTo("Compra no débito - CACAU SHOW");
  }

  @Test
  void itauCardCsvInvertsSignAndReportsBadLines() throws Exception {
    ItauCardCsvParser parser = new ItauCardCsvParser(props);

    ParseResult result = parser.parse(fixture("itau/fatura-20250611.csv"), ctx);

    // 13 linhas de dados, 1 com valor invalido
    assertThat(result.transactions()).hasSize(12);
    assertThat(result.errors())
        .singleElement()
        .satisfies(
            e -> {
              assertThat(e.lineNumber()).isEqualTo(13);
              assertThat(e.content()).contains("LOJA EXEMPLO");
            });
    // compra (positiva no arquivo) vira saida; pagamento/estorno (negativos) viram entrada
    assertThat(result.transactions().getFirst().amount()).isEqualByComparingTo("-7.24");
    assertThat(result.transactions())
        .filteredOn(t -> t.description().equals("PAGAMENTO EFETUADO"))
        .singleElement()
        .extracting(RawTransaction::amount)
        .isEqualTo(new BigDecimal("5131.59"));
    assertThat(result.transactions())
        .filteredOn(
            t ->
                t.description().startsWith("99APP")
                    && t.amount().compareTo(new BigDecimal("-7.10")) == 0)
        .hasSize(2);
  }

  @Test
  void nubankCardCsv() throws Exception {
    ParseResult result =
        new NubankCardCsvParser(props).parse(fixture("nubank/fatura-2026-05-10.csv"), ctx);

    assertThat(result.errors()).isEmpty();
    assertThat(result.transactions()).hasSize(6);
    assertThat(result.transactions().getFirst().amount()).isEqualByComparingTo("-54.90");
    assertThat(result.transactions().get(4).amount()).isEqualByComparingTo("1234.56");
  }

  @Test
  void nubankCardCsvWithBrazilianDecimals() throws Exception {
    // exportacao em pt-BR: valores com virgula decimal (antes "99,90" virava 9990,00)
    var csv =
        new ByteArrayInputStream(
            """
            date,title,amount
            2025-11-20,Contorno do Corpo,"99,90"
            2025-11-21,Loja Exemplo,"1.234,56"
            2025-11-22,Estorno Exemplo,"-15,00"
            2025-11-23,Padaria,12.5
            """
                .getBytes(StandardCharsets.UTF_8));

    ParseResult result = new NubankCardCsvParser(props).parse(csv, ctx);

    assertThat(result.errors()).isEmpty();
    assertThat(result.transactions())
        .extracting(RawTransaction::amount)
        .usingElementComparator(BigDecimal::compareTo)
        .containsExactly(
            new BigDecimal("-99.90"),
            new BigDecimal("-1234.56"),
            new BigDecimal("15.00"),
            new BigDecimal("-12.50"));
  }

  @Test
  void nubankAccountStatementIsRejectedOnCard() {
    // os aliases data/valor/descrição casariam e os sinais seriam invertidos
    assertThatThrownBy(
            () -> new NubankCardCsvParser(props).parse(fixture("nubank/conta-2026-04.csv"), ctx))
        .isInstanceOf(UnsupportedLayoutException.class)
        .hasMessageContaining("extrato de conta corrente");
  }

  @Test
  void nubankCardInvoiceIsRejectedOnCheckingAccount() {
    assertThatThrownBy(
            () ->
                new NubankAccountCsvParser(props)
                    .parse(fixture("nubank/fatura-2026-05-10.csv"), ctx))
        .isInstanceOf(UnsupportedLayoutException.class)
        .hasMessageContaining("fatura de cartão");
  }

  @Test
  void unknownHeaderIsRejectedWithHelpfulMessage() {
    var csv = new ByteArrayInputStream("foo,bar\n1,2\n".getBytes(StandardCharsets.UTF_8));

    assertThatThrownBy(() -> new NubankAccountCsvParser(props).parse(csv, ctx))
        .isInstanceOf(UnsupportedLayoutException.class)
        .hasMessageContaining("foo, bar");
  }

  @Test
  void emptyFileYieldsNothing() throws Exception {
    var csv = new ByteArrayInputStream(new byte[0]);
    ParseResult result = new ItauCardCsvParser(props).parse(csv, ctx);
    assertThat(result.transactions()).isEmpty();
  }
}
