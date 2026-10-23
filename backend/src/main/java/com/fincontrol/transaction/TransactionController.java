package com.fincontrol.transaction;

import com.fincontrol.shared.security.AuthenticatedUser;
import com.fincontrol.shared.web.PageResponse;
import com.fincontrol.transaction.TransactionDtos.BatchUpdateRequest;
import com.fincontrol.transaction.TransactionDtos.BatchUpdateResponse;
import com.fincontrol.transaction.TransactionDtos.CreateTransactionRequest;
import com.fincontrol.transaction.TransactionDtos.TransactionResponse;
import com.fincontrol.transaction.TransactionDtos.UpdateTransactionRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Transações")
@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {

  /**
   * So UUIDs: sem a restricao, "/export" com um Accept que nao inclui text/csv caia aqui e virava
   * "Failed to convert 'id'".
   */
  private static final String ID =
      "/{id:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}}";

  private final TransactionService service;
  private final TransactionCsvWriter csvWriter;

  @Operation(summary = "Lista paginada com busca, filtros e ordenação")
  @GetMapping
  public PageResponse<TransactionResponse> search(
      @AuthenticationPrincipal AuthenticatedUser user,
      @ParameterObject TransactionFilter filter,
      @Parameter(description = "Ordenação: competenceDate, transactionDate, amount, description")
          @ParameterObject
          @PageableDefault(size = 50)
          Pageable pageable) {
    return service.search(user.id(), filter, pageable);
  }

  @Operation(summary = "Exporta as transações filtradas em CSV")
  @GetMapping(value = "/export", produces = "text/csv")
  public void export(
      @AuthenticationPrincipal AuthenticatedUser user,
      @ParameterObject TransactionFilter filter,
      HttpServletResponse response)
      throws IOException {
    List<TransactionResponse> rows = service.searchForExport(user.id(), filter);
    response.setContentType("text/csv; charset=UTF-8");
    response.setHeader(
        HttpHeaders.CONTENT_DISPOSITION,
        "attachment; filename=\"transacoes-" + LocalDate.now() + ".csv\"");
    Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8);
    writer.write('﻿');
    csvWriter.write(rows, writer);
  }

  @GetMapping(ID)
  public TransactionResponse get(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return service.get(user.id(), id);
  }

  @Operation(summary = "Cadastra uma transação manual (ex.: gasto em dinheiro)")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public TransactionResponse create(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody CreateTransactionRequest request) {
    return service.create(user.id(), request);
  }

  @PutMapping(ID)
  public TransactionResponse update(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody UpdateTransactionRequest request) {
    return service.update(user.id(), id, request);
  }

  @Operation(summary = "Classificação em lote (categoria, tipo e tags)")
  @PatchMapping("/batch")
  public BatchUpdateResponse batchUpdate(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody BatchUpdateRequest request) {
    return service.batchUpdate(user.id(), request);
  }

  @DeleteMapping(ID)
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    service.delete(user.id(), id);
  }
}
