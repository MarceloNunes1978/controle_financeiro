package com.fincontrol.importing.parser;

/** O arquivo nao corresponde ao layout esperado (colunas nao encontradas, formato invalido). */
public class UnsupportedLayoutException extends RuntimeException {

  public UnsupportedLayoutException(String message) {
    super(message);
  }
}
