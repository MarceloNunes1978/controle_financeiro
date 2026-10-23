package com.fincontrol.importing.parser;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class FormatDetectorTest {

  private static final byte[] XLS = {
    (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1, 0, 0
  };
  private static final byte[] ZIP = {0x50, 0x4B, 0x03, 0x04, 0x14, 0x00};

  @Test
  void detectsByContentAndExtension() {
    assertThat(FormatDetector.detect("a.csv", bytes("data,valor\n"))).contains(StatementFormat.CSV);
    assertThat(FormatDetector.detect("a.OFX", bytes("OFXHEADER:100\n<OFX>")))
        .contains(StatementFormat.OFX);
    assertThat(FormatDetector.detect("a.xls", XLS)).contains(StatementFormat.XLS);
    assertThat(FormatDetector.detect("a.xlsx", ZIP)).contains(StatementFormat.XLSX);
  }

  @Test
  void rejectsMismatchedOrBinaryContent() {
    assertThat(FormatDetector.detect("a.csv", XLS)).isEmpty();
    assertThat(FormatDetector.detect("a.xlsx", bytes("data,valor"))).isEmpty();
    assertThat(FormatDetector.detect("a.csv", bytes("<OFX>"))).isEmpty();
    assertThat(FormatDetector.detect("a.exe", bytes("data,valor"))).isEmpty();
    assertThat(FormatDetector.detect("a.csv", new byte[] {0x4D, 0x5A, 0, 0, 0})).isEmpty();
    assertThat(FormatDetector.detect("a.csv", new byte[0])).isEmpty();
  }

  private static byte[] bytes(String s) {
    return s.getBytes(StandardCharsets.UTF_8);
  }
}
