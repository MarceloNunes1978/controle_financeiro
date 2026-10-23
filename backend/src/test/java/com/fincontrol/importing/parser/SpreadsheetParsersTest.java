package com.fincontrol.importing.parser;

import static com.fincontrol.importing.TestLayouts.fixture;
import static org.assertj.core.api.Assertions.assertThat;

import com.fincontrol.account.AccountType;
import com.fincontrol.account.Bank;
import com.fincontrol.importing.ImportProperties;
import com.fincontrol.importing.TestLayouts;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SpreadsheetParsersTest {

  private final ImportProperties props = TestLayouts.load();

  @ParameterizedTest
  @ValueSource(strings = {"itau/extrato-conta.xls", "itau/extrato-conta.xlsx"})
  void itauAccountSpreadsheet(String file) throws Exception {
    ItauAccountSpreadsheetParser parser = new ItauAccountSpreadsheetParser(props);
    assertThat(parser.supports(new ParserKey(Bank.ITAU, AccountType.CHECKING, StatementFormat.XLS)))
        .isTrue();
    assertThat(
            parser.supports(new ParserKey(Bank.ITAU, AccountType.CHECKING, StatementFormat.XLSX)))
        .isTrue();

    ParseResult result = parser.parse(fixture(file), new ParseContext(file));

    // saldos e titulos de secao sao ignorados; a linha com valor "abc" vira erro
    assertThat(result.transactions())
        .extracting(RawTransaction::description)
        .containsExactly(
            "PIX TRANSF  FULANO02/04",
            "PAG BOLETO  CONDOMINIO EXEMPLO",
            "REMUNERACAO/SALARIO",
            "PIX TRANSF  JOANA08/04",
            "CONTA DE LUZ");
    assertThat(result.transactions().get(0).date()).isEqualTo(LocalDate.of(2026, 4, 2));
    assertThat(result.transactions().get(0).amount()).isEqualByComparingTo("-120.00");
    // valor texto com formato brasileiro
    assertThat(result.transactions().get(1).amount()).isEqualByComparingTo("-4145.06");
    assertThat(result.transactions().get(2).amount()).isEqualByComparingTo("30003.58");
    assertThat(result.errors())
        .singleElement()
        .satisfies(e -> assertThat(e.content()).contains("TARIFA"));
  }

  @Test
  void itauCardSpreadsheetInvertsSign() throws Exception {
    ParseResult result =
        new ItauCardSpreadsheetParser(props)
            .parse(fixture("itau/fatura-cartao-20260511.xlsx"), new ParseContext("x.xlsx"));

    assertThat(result.errors()).isEmpty();
    assertThat(result.transactions()).hasSize(4);
    assertThat(result.transactions().get(0).amount()).isEqualByComparingTo("-230.15");
    assertThat(result.transactions().get(2).amount()).isEqualByComparingTo("1500.00");
  }

  @Test
  void itauPaidInvoiceSpreadsheet() throws Exception {
    ParseResult result =
        new ItauCardSpreadsheetParser(props)
            .parse(
                fixture("itau/fatura-paga-cartao.xlsx"),
                new ParseContext("fatura-paga-cartao.xlsx"));

    // vencimento lido do cabecalho (celula abaixo de "Vencimento"), nao do nome do arquivo
    assertThat(result.invoiceDueDate()).isEqualTo(LocalDate.of(2026, 4, 17));
    assertThat(result.errors()).isEmpty();
    // 14 lancamentos (fisico e virtual); "Subtotal" e o rodape sao ignorados
    assertThat(result.transactions()).hasSize(14);

    RawTransaction payment = result.transactions().get(0);
    assertThat(payment.description()).isEqualTo("Pagamento Efetuado");
    assertThat(payment.amount()).isEqualByComparingTo("1960.80");
    assertThat(payment.date()).isEqualTo(LocalDate.of(2026, 3, 17));

    RawTransaction purchase = result.transactions().get(1);
    // largura fixa "estabelecimento(22) cidade(13) pais": fica so o estabelecimento
    assertThat(purchase.description()).isEqualTo("Posto Exemplo");
    assertThat(purchase.amount()).isEqualByComparingTo("-247.67");
    assertThat(purchase.date()).isEqualTo(LocalDate.of(2026, 4, 9));

    // coluna "Parcelamento" anexada a descricao
    assertThat(result.transactions().get(2).description()).endsWith(" - Parcela 2/10");

    // estorno: valor negativo na fatura vira credito
    assertThat(result.transactions())
        .filteredOn(t -> t.description().startsWith("Estorno"))
        .singleElement()
        .satisfies(t -> assertThat(t.amount()).isEqualByComparingTo("56.50"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"02/10", "2/10", "2 de 10", "Parcela 02 de 10"})
  void installmentColumnFormats(String column) {
    assertThat(LayoutSpreadsheetParser.withInstallment("Loja", column))
        .isEqualTo("Loja - Parcela 2/10");
  }

  @Test
  void blankInstallmentColumnKeepsDescription() {
    assertThat(LayoutSpreadsheetParser.withInstallment("Loja", "")).isEqualTo("Loja");
  }
}
