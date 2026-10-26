package com.fincontrol.importing.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SupportTest {

  @Nested
  class Amounts {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
          "-21.00|.|-21.00",
          "7000.00|.|7000.00",
          "1,234.56|.|1234.56",
          "R$ 1.234,56|,|1234.56",
          "4.145,06-|,|-4145.06",
          "(123,45)|,|-123.45",
          "+10|.|10.00",
          "0,5|,|0.50",
          // auto: fatura Nubank exportada em pt-BR ou en
          "99,90|auto|99.90",
          "99.90|auto|99.90",
          "-99,90|auto|-99.90",
          "1.234,56|auto|1234.56",
          "1,234.56|auto|1234.56",
          "1.234|auto|1234.00",
          "1,234|auto|1234.00",
          "58455|auto|58455.00",
          "0,5|auto|0.50",
          "12.345.678,90|auto|12345678.90",
        })
    void parses(String raw, String separator, String expected) {
      assertThat(AmountParser.parse(raw, separator)).isEqualByComparingTo(expected);
    }

    @Test
    void rejectsGarbage() {
      assertThatThrownBy(() -> AmountParser.parse("abc", "."))
          .isInstanceOf(IllegalArgumentException.class);
      assertThatThrownBy(() -> AmountParser.parse(" ", "."))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void neverUsesBinaryFloatingPointArtifacts() {
      assertThat(AmountParser.fromNumeric(0.1 + 0.2)).isEqualTo(new BigDecimal("0.30"));
    }
  }

  @Nested
  class Dates {

    @Test
    void triesEachFormat() {
      DateParser parser = new DateParser(List.of("yyyy-MM-dd", "dd/MM/yyyy"));
      assertThat(parser.parse("2026-04-03")).isEqualTo(LocalDate.of(2026, 4, 3));
      assertThat(parser.parse("03/04/2026")).isEqualTo(LocalDate.of(2026, 4, 3));
      assertThatThrownBy(() -> parser.parse("31/02/2026"))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }

  @Nested
  class Installments {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
          "ALURA             09/12|ALURA|9|12",
          "Smiles Club Smiles01/12|Smiles Club Smiles|1|12",
          "224 - BF BOULEVARD09/10|224 - BF BOULEVARD|9|10",
          "Loja de Eletronicos - Parcela 2/6|Loja de Eletronicos|2|6",
        })
    void extracts(String description, String clean, short number, short total) {
      assertThat(InstallmentExtractor.extract(description))
          .hasValueSatisfying(
              i -> {
                assertThat(i.cleanDescription()).isEqualTo(clean);
                assertThat(i.number()).isEqualTo(number);
                assertThat(i.total()).isEqualTo(total);
              });
    }

    @ParameterizedTest
    @CsvSource({"SACOLAO CENT-CT  E 2", "UBER* TRIP", "LOJA 13/12", "LOJA 01/01", "01/12"})
    void ignoresNonInstallments(String description) {
      assertThat(InstallmentExtractor.extract(description)).isEmpty();
    }
  }

  @Nested
  class Descriptions {

    @Test
    void shortensNubankTransfers() {
      assertThat(
              DescriptionCleaner.clean(
                  "Transferência enviada pelo Pix - MARIA TESTE - •••.333.444-•• - NU PAGAMENTOS - IP (0260) Agência: 1 Conta: 1-1"))
          .isEqualTo("Transferência enviada pelo Pix - MARIA TESTE");
      assertThat(DescriptionCleaner.clean("99APP       *99App")).isEqualTo("99APP *99App");
    }
  }

  @Nested
  class Dedup {

    private final UUID account = UUID.randomUUID();
    private final LocalDate day = LocalDate.of(2025, 5, 27);

    @Test
    void identicalRowsInSameFileGetDistinctButStableHashes() {
      DedupHasher first = new DedupHasher(account);
      String a = first.next(day, new BigDecimal("-7.10"), "99APP       *99App", null);
      String b = first.next(day, new BigDecimal("-7.10"), "99APP       *99App", null);
      assertThat(a).isNotEqualTo(b);

      // reimportar o mesmo arquivo gera exatamente os mesmos hashes
      DedupHasher again = new DedupHasher(account);
      assertThat(again.next(day, new BigDecimal("-7.1"), "99app *99APP", null)).isEqualTo(a);
      assertThat(again.next(day, new BigDecimal("-7.10"), "99APP *99App", null)).isEqualTo(b);
    }

    @Test
    void hashDependsOnAccountAmountAndBankId() {
      String base = new DedupHasher(account).next(day, BigDecimal.ONE, "X", "id-1");
      assertThat(new DedupHasher(UUID.randomUUID()).next(day, BigDecimal.ONE, "X", "id-1"))
          .isNotEqualTo(base);
      assertThat(new DedupHasher(account).next(day, BigDecimal.TEN, "X", "id-1"))
          .isNotEqualTo(base);
      assertThat(new DedupHasher(account).next(day, BigDecimal.ONE, "X", "id-2"))
          .isNotEqualTo(base);
    }
  }
}
