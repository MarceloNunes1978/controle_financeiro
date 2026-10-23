package com.fincontrol.importing.parser;

import com.fincontrol.importing.parser.ParseResult.LineError;
import com.fincontrol.importing.support.AmountParser;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Parser OFX generico (1.x SGML e 2.x XML), usado para qualquer banco e tipo de conta. No OFX os
 * debitos ja vem negativos, inclusive em faturas de cartao, entao o sinal e mantido.
 */
@Component
public class OfxStatementParser implements StatementParser {

  private static final Pattern TRANSACTION =
      Pattern.compile("<STMTTRN>(.*?)</STMTTRN>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
  private static final DateTimeFormatter OFX_DATE = DateTimeFormatter.BASIC_ISO_DATE;
  private static final int MAX_BYTES = 10 * 1024 * 1024;

  @Override
  public boolean supports(ParserKey key) {
    return key.format() == StatementFormat.OFX;
  }

  @Override
  public ParseResult parse(InputStream input, ParseContext context) throws IOException {
    byte[] bytes = input.readNBytes(MAX_BYTES);
    String content = new String(bytes, charsetOf(bytes));
    if (!content.toUpperCase(Locale.ROOT).contains("<OFX>")) {
      throw new UnsupportedLayoutException("Arquivo OFX inválido: bloco <OFX> não encontrado.");
    }

    List<RawTransaction> transactions = new ArrayList<>();
    List<LineError> errors = new ArrayList<>();
    Matcher m = TRANSACTION.matcher(content);
    int index = 0;
    while (m.find()) {
      index++;
      String block = m.group(1);
      try {
        String rawDate = tag(block, "DTPOSTED");
        String rawAmount = tag(block, "TRNAMT");
        if (rawDate == null || rawDate.length() < 8 || rawAmount == null) {
          throw new IllegalArgumentException("DTPOSTED/TRNAMT ausente");
        }
        LocalDate date = LocalDate.parse(rawDate.substring(0, 8), OFX_DATE);
        BigDecimal amount = parseAmount(rawAmount);
        String memo = tag(block, "MEMO");
        String name = tag(block, "NAME");
        String description = memo != null && !memo.isBlank() ? memo : name;
        if (description == null || description.isBlank()) {
          throw new IllegalArgumentException("descrição ausente");
        }
        transactions.add(
            new RawTransaction(index, date, description.trim(), amount, tag(block, "FITID")));
      } catch (RuntimeException e) {
        errors.add(new LineError(index, block.trim().replaceAll("\\s+", " "), e.getMessage()));
      }
    }
    return ParseResult.of(transactions, errors);
  }

  /** Valor da tag em SGML ({@code <TAG>valor}) ou XML ({@code <TAG>valor</TAG>}). */
  static String tag(String block, String name) {
    Matcher m =
        Pattern.compile("<" + name + ">([^<\\r\\n]*)", Pattern.CASE_INSENSITIVE).matcher(block);
    return m.find() ? unescape(m.group(1).trim()) : null;
  }

  private static BigDecimal parseAmount(String raw) {
    // Alguns bancos brasileiros usam virgula decimal no OFX.
    String separator = raw.contains(",") && !raw.contains(".") ? "," : ".";
    return AmountParser.parse(raw, separator);
  }

  private static Charset charsetOf(byte[] bytes) {
    String head =
        new String(bytes, 0, Math.min(bytes.length, 1024), StandardCharsets.ISO_8859_1)
            .toUpperCase(Locale.ROOT);
    if (head.contains("ENCODING=\"UTF-8\"")
        || head.contains("CHARSET:UTF-8")
        || head.contains("ENCODING:UTF-8")) {
      return StandardCharsets.UTF_8;
    }
    return Charset.forName("windows-1252");
  }

  private static String unescape(String value) {
    return value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&");
  }
}
