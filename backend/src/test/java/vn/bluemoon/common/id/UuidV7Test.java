package vn.bluemoon.common.id;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UuidV7Test {

  private static final int IETF_VARIANT = 2;

  @Test
  void shouldGenerateRfc9562Version7WithIetfVariant() {
    UUID id = UuidV7.generate();

    assertThat(id.version()).isEqualTo(7);
    assertThat(id.variant()).isEqualTo(IETF_VARIANT);
  }

  @Test
  void shouldEmbedTheCurrentTimestampInTheFirst48Bits() {
    long before = System.currentTimeMillis();
    UUID id = UuidV7.generate();
    long after = System.currentTimeMillis();

    assertThat(id.getMostSignificantBits() >>> 16).isBetween(before, after);
  }

  @Test
  void shouldGenerateDistinctIdentifiers() {
    Set<UUID> ids = new HashSet<>();
    for (int index = 0; index < 1_000; index++) {
      ids.add(UuidV7.generate());
    }

    assertThat(ids).hasSize(1_000);
  }
}
