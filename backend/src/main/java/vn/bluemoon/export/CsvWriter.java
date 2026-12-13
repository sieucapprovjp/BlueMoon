package vn.bluemoon.export;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

/**
 * RFC 4180 CSV for spreadsheets: UTF-8 with a byte-order mark (so Excel reads Vietnamese), CRLF line ends,
 * and protection against formula injection from user-entered text.
 */
public final class CsvWriter {
  private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
  /** Phone numbers such as +84 912 345 678 legitimately start with a sign. */
  private static final Pattern PLAIN_NUMBER = Pattern.compile("[+-]?[0-9][0-9 ().-]*");
  private final StringBuilder out = new StringBuilder();

  public CsvWriter row(List<String> cells) {
    for (int i = 0; i < cells.size(); i++) {
      if (i > 0) out.append(',');
      out.append(escape(cells.get(i)));
    }
    out.append("\r\n");
    return this;
  }

  public byte[] toBytes() {
    byte[] body = out.toString().getBytes(StandardCharsets.UTF_8);
    byte[] all = new byte[BOM.length + body.length];
    System.arraycopy(BOM, 0, all, 0, BOM.length);
    System.arraycopy(body, 0, all, BOM.length, body.length);
    return all;
  }

  static String escape(String value) {
    if (value == null || value.isEmpty()) return "";
    String safe = neutralizeFormula(value);
    boolean quote = safe.indexOf(',') >= 0 || safe.indexOf('"') >= 0 || safe.indexOf('\n') >= 0
        || safe.indexOf('\r') >= 0;
    return quote ? '"' + safe.replace("\"", "\"\"") + '"' : safe;
  }

  /** A leading apostrophe makes spreadsheets treat the cell as text instead of a formula. */
  static String neutralizeFormula(String value) {
    char first = value.charAt(0);
    boolean risky = first == '=' || first == '@' || first == '\t' || first == '\r'
        || ((first == '+' || first == '-') && !PLAIN_NUMBER.matcher(value).matches());
    return risky ? "'" + value : value;
  }
}
