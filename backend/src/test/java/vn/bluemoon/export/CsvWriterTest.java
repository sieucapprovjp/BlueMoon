package vn.bluemoon.export;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class CsvWriterTest {
  @Test
  void writesBomCrlfAndQuotesOnlyWhenNeeded() {
    byte[] bytes = new CsvWriter()
        .row(List.of("Họ và tên", "Ghi chú"))
        .row(List.of("Nguyễn Văn A", "có \"dấu\", phẩy\nxuống dòng"))
        .toBytes();
    assertThat(Arrays.copyOf(bytes, 3)).containsExactly((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
    String text = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
    assertThat(text).isEqualTo("Họ và tên,Ghi chú\r\nNguyễn Văn A,\"có \"\"dấu\"\", phẩy\nxuống dòng\"\r\n");
  }

  @Test
  void neutralizesSpreadsheetFormulasButKeepsPhoneNumbers() {
    assertThat(CsvWriter.escape("=HYPERLINK(\"http://x\")")).isEqualTo("\"'=HYPERLINK(\"\"http://x\"\")\"");
    assertThat(CsvWriter.escape("@cmd")).isEqualTo("'@cmd");
    assertThat(CsvWriter.escape("+cmd|' /C calc'!A0")).isEqualTo("'+cmd|' /C calc'!A0");
    assertThat(CsvWriter.escape("-1+2")).isEqualTo("'-1+2");
    assertThat(CsvWriter.escape("+84 912 345 678")).isEqualTo("+84 912 345 678");
    assertThat(CsvWriter.escape("0912345678")).isEqualTo("0912345678");
    assertThat(CsvWriter.escape(null)).isEmpty();
  }
}
