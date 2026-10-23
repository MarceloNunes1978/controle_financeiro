package com.fincontrol.importing.parser;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Seleciona o parser registrado para a combinacao banco + tipo de conta + formato. */
@Component
public class ParserFactory {

  private final List<StatementParser> parsers;

  public ParserFactory(List<StatementParser> parsers) {
    this.parsers = List.copyOf(parsers);
  }

  public Optional<StatementParser> find(ParserKey key) {
    return parsers.stream().filter(p -> p.supports(key)).findFirst();
  }
}
