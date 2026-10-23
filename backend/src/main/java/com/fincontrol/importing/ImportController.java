package com.fincontrol.importing;

import com.fincontrol.importing.ImportDtos.ConfirmImportRequest;
import com.fincontrol.importing.ImportDtos.ConfirmImportResponse;
import com.fincontrol.importing.ImportDtos.ImportHistoryItem;
import com.fincontrol.importing.ImportDtos.ImportPreviewResponse;
import com.fincontrol.shared.error.BusinessException;
import com.fincontrol.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Importação de extratos")
@RestController
@RequestMapping("/api/imports")
@RequiredArgsConstructor
public class ImportController {

  private final ImportService service;

  @Operation(
      summary = "Envia um extrato (OFX, CSV, XLS, XLSX) e devolve a pré-visualização",
      description =
          "Nada é gravado como transação até a confirmação. Para cartões, o vencimento da fatura "
              + "é detectado pelo nome do arquivo (ex.: fatura-20250611.csv) ou pode ser informado.")
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public ImportPreviewResponse upload(
      @AuthenticationPrincipal AuthenticatedUser user,
      @RequestParam UUID accountId,
      @RequestParam MultipartFile file,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate invoiceDueDate)
      throws IOException {
    if (file.isEmpty()) {
      throw new BusinessException(HttpStatus.BAD_REQUEST, "Selecione um arquivo.");
    }
    return service.preview(
        user.id(), accountId, file.getOriginalFilename(), file.getBytes(), invoiceDueDate);
  }

  @Operation(summary = "Histórico de importações")
  @GetMapping
  public List<ImportHistoryItem> history(@AuthenticationPrincipal AuthenticatedUser user) {
    return service.history(user.id());
  }

  @GetMapping("/{id}")
  public ImportPreviewResponse get(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return service.get(user.id(), id);
  }

  @Operation(summary = "Confirma a importação, com os ajustes de classificação da pré-visualização")
  @PostMapping("/{id}/confirm")
  public ConfirmImportResponse confirm(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody(required = false) ConfirmImportRequest request) {
    return service.confirm(user.id(), id, request);
  }

  @Operation(summary = "Cancela a pré-visualização ou desfaz uma importação confirmada")
  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void cancel(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    service.cancel(user.id(), id);
  }
}
