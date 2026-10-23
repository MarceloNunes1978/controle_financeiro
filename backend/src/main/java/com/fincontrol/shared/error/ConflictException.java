package com.fincontrol.shared.error;

import org.springframework.http.HttpStatus;

public class ConflictException extends BusinessException {

  public ConflictException(String message) {
    super(HttpStatus.CONFLICT, message);
  }
}
