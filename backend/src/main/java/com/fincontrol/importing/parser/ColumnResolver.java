package com.fincontrol.importing.parser;

import com.fincontrol.shared.text.TextNormalizer;
import java.util.List;

/** Localiza colunas pelo nome, comparando aliases sem caixa, acentos ou BOM. */
final class ColumnResolver {

  private ColumnResolver() {}

  static int indexOf(List<String> headers, List<String> aliases) {
    for (String alias : aliases) {
      String wanted = TextNormalizer.normalize(alias);
      for (int i = 0; i < headers.size(); i++) {
        if (TextNormalizer.normalize(clean(headers.get(i))).equals(wanted)) {
          return i;
        }
      }
    }
    return -1;
  }

  static String clean(String header) {
    return header == null ? "" : header.replace("﻿", "").trim();
  }
}
