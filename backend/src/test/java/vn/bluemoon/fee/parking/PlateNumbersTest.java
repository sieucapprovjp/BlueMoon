package vn.bluemoon.fee.parking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.bluemoon.fee.common.FeeException;

class PlateNumbersTest {
  @Test
  void trimsUppercasesAndStripsSeparators() {
    assertThat(PlateNumbers.require("plateNumber", " 59-a1 123.45 ")).isEqualTo("59A112345");
    assertThat(PlateNumbers.require("plateNumber", "30 F-123.45")).isEqualTo("30F12345");
    assertThat(PlateNumbers.normalize(null)).isEmpty();
    assertThat(PlateNumbers.require("plateNumber", "59A112345"))
        .isEqualTo(PlateNumbers.require("plateNumber", "59-a1-123.45"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   ", "--", "ABC", "1234567890123", "59A1_2345", "59A1/2345", "59Á12345"})
  void rejectsPlatesThatDoNotFitTheApprovedPattern(String raw) {
    FeeException failure = assertThrows(FeeException.class, () -> PlateNumbers.require("plateNumber", raw));
    assertThat(failure.field()).isEqualTo("plateNumber");
  }
}
