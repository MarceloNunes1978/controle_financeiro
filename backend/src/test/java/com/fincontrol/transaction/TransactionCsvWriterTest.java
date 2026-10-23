package com.fincontrol.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import com.fincontrol.account.Bank;
import com.fincontrol.category.CategoryType;
import com.fincontrol.transaction.TransactionDtos.CategoryRef;
import com.fincontrol.transaction.TransactionDtos.TagRef;
import com.fincontrol.transaction.TransactionDtos.TransactionResponse;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransactionCsvWriterTest {

  @Test
  void writesExcelFriendlyCsv() throws Exception {
    TransactionResponse tx =
        new TransactionResponse(
            UUID.randomUUID(),
            UUID.randomUUID(),
            "Itaú 3345",
            Bank.ITAU,
            LocalDate.of(2025, 9, 16),
            LocalDate.of(2026, 6, 11),
            "Loja; com ponto e vírgula",
            "LOJA",
            new BigDecimal("-1328.98"),
            TransactionKind.EXPENSE,
            new CategoryRef(
                UUID.randomUUID(), "Compras", CategoryType.EXPENSE, null, "#000000", "x"),
            List.of(new TagRef(UUID.randomUUID(), "casa", "#000000")),
            (short) 9,
            (short) 10,
            TransactionSource.IMPORT,
            null,
            null);
    StringWriter out = new StringWriter();

    new TransactionCsvWriter().write(List.of(tx), out);

    String[] lines = out.toString().split("\r\n");
    assertThat(lines[0]).startsWith("Data;Competência;Conta;Descrição;Valor");
    assertThat(lines[1])
        .isEqualTo(
            "16/09/2025;11/06/2026;Itaú 3345;\"Loja; com ponto e vírgula\";-1328,98;Despesa;Compras;casa;9/10;");
  }
}
