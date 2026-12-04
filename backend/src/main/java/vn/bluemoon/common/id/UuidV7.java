package vn.bluemoon.common.id;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Generates RFC 9562 version 7 UUIDs.
 *
 * <p>The first 48 bits hold a Unix epoch timestamp in milliseconds, so application-created
 * identifiers are time-ordered like the {@code uuidv7()} column default required by
 * {@code docs/architecture/database_schema.md}.
 */
public final class UuidV7 {

  private static final int VERSION = 7;
  private static final long TIMESTAMP_MASK = 0x0000_FFFF_FFFF_FFFFL;
  private static final long VERSION_BITS = (long) VERSION << 12;
  private static final long RANDOM_A_MASK = 0x0000_0000_0000_0FFFL;
  private static final long VARIANT_BITS = 0x8000_0000_0000_0000L;
  private static final long RANDOM_B_MASK = 0x3FFF_FFFF_FFFF_FFFFL;
  private static final SecureRandom RANDOM = new SecureRandom();

  private UuidV7() {
  }

  public static UUID generate() {
    long timestamp = System.currentTimeMillis() & TIMESTAMP_MASK;
    long mostSignificantBits =
        (timestamp << 16) | VERSION_BITS | (RANDOM.nextLong() & RANDOM_A_MASK);
    long leastSignificantBits = (RANDOM.nextLong() & RANDOM_B_MASK) | VARIANT_BITS;
    return new UUID(mostSignificantBits, leastSignificantBits);
  }
}
