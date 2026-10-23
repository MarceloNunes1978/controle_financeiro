package com.fincontrol.transaction;

import com.fincontrol.account.Bank;
import com.fincontrol.category.CategoryType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class TransactionDtos {

  private TransactionDtos() {}

  public record CategoryRef(
      UUID id, String name, CategoryType type, UUID parentId, String color, String icon) {}

  public record TagRef(UUID id, String name, String color) {}

  public record TransactionResponse(
      UUID id,
      UUID accountId,
      String accountNickname,
      Bank accountBank,
      LocalDate transactionDate,
      LocalDate competenceDate,
      String description,
      String originalDescription,
      BigDecimal amount,
      TransactionKind kind,
      CategoryRef category,
      List<TagRef> tags,
      Short installmentNumber,
      Short installmentTotal,
      TransactionSource source,
      String notes,
      UUID transferPairId) {}

  /** Lancamento manual (ex.: gasto em dinheiro). Valor com sinal: negativo = saida. */
  public record CreateTransactionRequest(
      @NotNull(message = "Informe a conta") UUID accountId,
      @NotNull(message = "Informe a data") LocalDate transactionDate,
      @NotBlank(message = "Informe a descrição") @Size(max = 255) String description,
      @NotNull(message = "Informe o valor")
          @Digits(integer = 17, fraction = 2, message = "Valor inválido")
          BigDecimal amount,
      TransactionKind kind,
      UUID categoryId,
      List<UUID> tagIds,
      @Size(max = 500) String notes) {}

  /**
   * Edicao de uma transacao. Data, valor e conta so podem mudar em lancamentos manuais; os
   * importados refletem o extrato do banco.
   */
  public record UpdateTransactionRequest(
      UUID accountId,
      LocalDate transactionDate,
      LocalDate competenceDate,
      @NotBlank(message = "Informe a descrição") @Size(max = 255) String description,
      @Digits(integer = 17, fraction = 2, message = "Valor inválido") BigDecimal amount,
      @NotNull(message = "Informe o tipo") TransactionKind kind,
      UUID categoryId,
      List<UUID> tagIds,
      @Size(max = 500) String notes) {}

  /** Classificacao em lote. Campos nulos nao sao alterados. */
  public record BatchUpdateRequest(
      @NotEmpty(message = "Selecione ao menos uma transação") @Size(max = 1000) List<UUID> ids,
      UUID categoryId,
      Boolean clearCategory,
      TransactionKind kind,
      List<UUID> addTagIds,
      List<UUID> removeTagIds) {}

  public record BatchUpdateResponse(int updated) {}
}
