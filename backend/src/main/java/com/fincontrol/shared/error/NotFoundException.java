package com.fincontrol.shared.error;

/** Recurso inexistente ou pertencente a outro usuario (nunca revelamos a diferenca). */
public class NotFoundException extends RuntimeException {

  public NotFoundException(String message) {
    super(message);
  }
}
