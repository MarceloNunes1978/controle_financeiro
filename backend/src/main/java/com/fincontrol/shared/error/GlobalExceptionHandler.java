package com.fincontrol.shared.error;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Converte excecoes em Problem Details (RFC 7807 / 9457) com mensagens em pt-BR. */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  private static final String TYPE_BASE = "https://fincontrol.local/problems/";

  @ExceptionHandler(NotFoundException.class)
  ProblemDetail handleNotFound(NotFoundException ex) {
    return problem(HttpStatus.NOT_FOUND, "not-found", "Recurso não encontrado", ex.getMessage());
  }

  @ExceptionHandler(BusinessException.class)
  ProblemDetail handleBusiness(BusinessException ex) {
    return problem(ex.getStatus(), "business-rule", "Operação não permitida", ex.getMessage());
  }

  @ExceptionHandler(BadCredentialsException.class)
  ProblemDetail handleBadCredentials(BadCredentialsException ex) {
    return problem(
        HttpStatus.UNAUTHORIZED, "unauthorized", "Não autenticado", "E-mail ou senha inválidos.");
  }

  @ExceptionHandler(AccessDeniedException.class)
  ProblemDetail handleAccessDenied(AccessDeniedException ex) {
    return problem(
        HttpStatus.FORBIDDEN, "forbidden", "Acesso negado", "Você não tem acesso a este recurso.");
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ProblemDetail handleIntegrity(DataIntegrityViolationException ex) {
    log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
    return problem(
        HttpStatus.CONFLICT,
        "conflict",
        "Conflito de dados",
        "A operação conflita com dados existentes (registro duplicado ou em uso).");
  }

  @ExceptionHandler(IllegalArgumentException.class)
  ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
    return problem(HttpStatus.BAD_REQUEST, "bad-request", "Requisição inválida", ex.getMessage());
  }

  @ExceptionHandler(Exception.class)
  ProblemDetail handleUnexpected(Exception ex) {
    log.error("Unexpected error", ex);
    return problem(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "internal",
        "Erro interno",
        "Ocorreu um erro inesperado. Tente novamente em instantes.");
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    Map<String, String> errors = new LinkedHashMap<>();
    ex.getBindingResult()
        .getFieldErrors()
        .forEach(e -> errors.putIfAbsent(e.getField(), e.getDefaultMessage()));
    ex.getBindingResult()
        .getGlobalErrors()
        .forEach(e -> errors.putIfAbsent(e.getObjectName(), e.getDefaultMessage()));
    ProblemDetail body =
        problem(
            HttpStatus.BAD_REQUEST,
            "validation",
            "Dados inválidos",
            "Verifique os campos destacados.");
    body.setProperty("errors", errors);
    return ResponseEntity.badRequest().body(body);
  }

  @Override
  protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
      MaxUploadSizeExceededException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
        .body(
            problem(
                HttpStatus.CONTENT_TOO_LARGE,
                "file-too-large",
                "Arquivo muito grande",
                "O arquivo excede o tamanho máximo permitido."));
  }

  public static ProblemDetail problem(
      HttpStatusCode status, String type, String title, String detail) {
    ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
    pd.setType(URI.create(TYPE_BASE + type));
    pd.setTitle(title);
    return pd;
  }
}
