package com.fincontrol.importing.parser;

import java.io.IOException;
import java.io.InputStream;

/**
 * Estrategia de leitura de um extrato. Para suportar um novo banco/formato, crie um novo
 * {@code @Component} que implemente esta interface (e, se for CSV/planilha, uma entrada em {@code
 * import-layouts.yml}); nenhum codigo existente precisa mudar.
 */
public interface StatementParser {

  boolean supports(ParserKey key);

  ParseResult parse(InputStream input, ParseContext context) throws IOException;
}
