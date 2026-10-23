package com.fincontrol.importing;

import com.fincontrol.importing.parser.StatementFormat;
import com.fincontrol.transaction.TransactionKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ImportDtos {

  private ImportDtos() {}

  public record ImportSummary(int total, int toImport, int duplicates, int errors) {}

  public record ImportItemResponse(
      UUID id,
      int lineNumber,
      LocalDate transactionDate,
      LocalDate competenceDate,
      String description,
      String originalDescription,
      BigDecimal amount,
      TransactionKind kind,
      UUID categoryId,
      List<UUID> tagIds,
      Short installmentNumber,
      Short installmentTotal,
      boolean duplicate,
      String errorMessage) {}

  public record ImportPreviewResponse(
      UUID id,
      UUID accountId,
      String accountNickname,
      String fileName,
      StatementFormat format,
      ImportStatus status,
      LocalDate invoiceDueDate,
      ImportSummary summary,
      List<ImportItemResponse> items) {}

  /** Ajustes feitos pelo usuario na pre-visualizacao; itens nao listados seguem a sugestao. */
  public record ItemOverride(
      @NotNull UUID id, UUID categoryId, TransactionKind kind, List<UUID> tagIds, boolean skip) {}

  public record ConfirmImportRequest(@Valid List<ItemOverride> items, LocalDate invoiceDueDate) {}

  public record ConfirmImportResponse(
      UUID id, int imported, int duplicates, int errors, int skipped, int transfersPaired) {}

  public record ImportHistoryItem(
      UUID id,
      UUID accountId,
      String accountNickname,
      String fileName,
      StatementFormat format,
      ImportStatus status,
      LocalDate invoiceDueDate,
      int importedCount,
      int duplicateCount,
      int errorCount,
      Instant createdAt) {}
}
