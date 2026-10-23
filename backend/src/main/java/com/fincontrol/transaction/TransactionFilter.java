package com.fincontrol.transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Filtros da listagem de transacoes (query string). O periodo considera a data de competencia, a
 * mesma usada por dashboards e orcamentos.
 */
public record TransactionFilter(
    String search,
    List<UUID> accountIds,
    List<UUID> categoryIds,
    Boolean uncategorized,
    List<UUID> tagIds,
    List<TransactionKind> kinds,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
    BigDecimal minAmount,
    BigDecimal maxAmount) {

  public TransactionFilter withCategoryIds(List<UUID> expanded) {
    return new TransactionFilter(
        search, accountIds, expanded, uncategorized, tagIds, kinds, from, to, minAmount, maxAmount);
  }
}
