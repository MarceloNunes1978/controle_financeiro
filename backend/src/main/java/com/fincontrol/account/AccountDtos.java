package com.fincontrol.account;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AccountDtos {

  private AccountDtos() {}

  public record AccountRequest(
      @NotNull(message = "Informe o tipo da conta") AccountType type,
      @NotNull(message = "Informe o banco") Bank bank,
      @NotBlank(message = "Informe um apelido") @Size(max = 80) String nickname,
      @Size(max = 10) String branch,
      @Size(max = 20) String accountNumber,
      @Pattern(regexp = "^\\d{4}$", message = "Informe os 4 últimos dígitos do cartão")
          String cardLastDigits,
      @Min(1) @Max(31) Short closingDay,
      @Min(1) @Max(31) Short dueDay,
      Boolean active,
      // conta corrente do banco que emitiu o cartao; o banco do cartao passa a ser o dela
      UUID parentAccountId) {

    @JsonIgnore
    @AssertTrue(message = "Para cartões, informe o dia de fechamento e o de vencimento da fatura")
    public boolean isCardInfoComplete() {
      return type != AccountType.CREDIT_CARD || (closingDay != null && dueDay != null);
    }
  }

  public record AccountResponse(
      UUID id,
      AccountType type,
      Bank bank,
      String nickname,
      String branch,
      String accountNumber,
      String cardLastDigits,
      Short closingDay,
      Short dueDay,
      boolean active,
      UUID parentAccountId) {}
}
