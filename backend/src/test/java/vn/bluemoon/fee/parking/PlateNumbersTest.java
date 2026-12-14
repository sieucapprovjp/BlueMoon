package vn.bluemoon.fee.parking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.bluemoon.fee.common.FeeException;

class PlateNumbersTest {
  @Test
  void uppercasesAndRemovesWhitespaceOnly() {
    assertThat(PlateNumbers.require("plateNumber", " 59-a1 123.45 ")).isEqualTo("59-A1123.45");
    assertThat(PlateNumbers.require("plateNumber", "30 f\t12345")).isEqualTo("30F12345");
    assertThat(PlateNumbers.normalize(null)).isEmpty();
    assertThat(PlateNumbers.require("plateNumber", "59a1 12345"))
        .isEqualTo(PlateNumbers.require("plateNumber", "59A112345"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   ", "\t\n"})
  void rejectsBlankPlates(String raw) {
    FeeException failure = assertThrows(FeeException.class, () -> PlateNumbers.require("plateNumber", raw));
    assertThat(failure.field()).isEqualTo("plateNumber");
  }

  @Test
  void rejectsPlatesLongerThanTheColumn() {
    String tooLong = "A".repeat(PlateNumbers.MAX_LENGTH + 1);
    FeeException failure = assertThrows(FeeException.class, () -> PlateNumbers.require("plateNumber", tooLong));
    assertThat(failure.field()).isEqualTo("plateNumber");
    assertThat(PlateNumbers.require("plateNumber", "A".repeat(PlateNumbers.MAX_LENGTH)))
        .hasSize(PlateNumbers.MAX_LENGTH);
  }
}
