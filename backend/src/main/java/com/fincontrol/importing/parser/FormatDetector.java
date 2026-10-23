package com.fincontrol.importing.parser;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/**
 * Identifica o formato pelo conteudo (assinatura binaria) e confere com a extensao, rejeitando
 * arquivos disfarcados (ex.: executavel renomeado para .csv).
 */
public final class FormatDetector {

  private static final byte[] OLE2 = {
    (byte) 0xD0, (byte) 0xCF, (byte) 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1
  };
  private static final byte[] ZIP = {0x50, 0x4B, 0x03, 0x04};

  private FormatDetector() {}

  public static Optional<StatementFormat> detect(String fileName, byte[] content) {
    String ext = extension(fileName);
    if (content.length == 0) {
      return Optional.empty();
    }
    if (startsWith(content, OLE2)) {
      return ext.equals("xls") ? Optional.of(StatementFormat.XLS) : Optional.empty();
    }
    if (startsWith(content, ZIP)) {
      return ext.equals("xlsx") ? Optional.of(StatementFormat.XLSX) : Optional.empty();
    }
    if (!looksLikeText(content)) {
      return Optional.empty();
    }
    String head =
        new String(content, 0, Math.min(content.length, 2048), StandardCharsets.ISO_8859_1)
            .toUpperCase(Locale.ROOT);
    boolean ofx = head.contains("OFXHEADER") || head.contains("<OFX>");
    if (ofx) {
      return ext.equals("ofx") ? Optional.of(StatementFormat.OFX) : Optional.empty();
    }
    return ext.equals("csv") ? Optional.of(StatementFormat.CSV) : Optional.empty();
  }

  static String extension(String fileName) {
    if (fileName == null) {
      return "";
    }
    int dot = fileName.lastIndexOf('.');
    return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
  }

  private static boolean startsWith(byte[] content, byte[] signature) {
    if (content.length < signature.length) {
      return false;
    }
    for (int i = 0; i < signature.length; i++) {
      if (content[i] != signature[i]) {
        return false;
      }
    }
    return true;
  }

  /** Texto nao tem bytes NUL nem excesso de caracteres de controle. */
  private static boolean looksLikeText(byte[] content) {
    int sample = Math.min(content.length, 4096);
    int control = 0;
    for (int i = 0; i < sample; i++) {
      int b = content[i] & 0xFF;
      if (b == 0) {
        return false;
      }
      if (b < 0x09 || (b > 0x0D && b < 0x20)) {
        control++;
      }
    }
    return control <= sample / 100;
  }
}
