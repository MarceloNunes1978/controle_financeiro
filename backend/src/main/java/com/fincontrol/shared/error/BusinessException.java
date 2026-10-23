package com.fincontrol.shared.error;

import org.springframework.http.HttpStatus;

/** Violacao de regra de negocio; a mensagem e exibida ao usuario (pt-BR). */
public class BusinessException extends RuntimeException {

  private final HttpStatus status;

  public BusinessException(String message) {
    this(HttpStatus.UNPROCESSABLE_CONTENT, message);
  }

  public BusinessException(HttpStatus status, String message) {
    super(message);
    this.status = status;
  }

  public HttpStatus getStatus() {
    return status;
  }
}
