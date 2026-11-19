package vn.bluemoon.temporaryrecord;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import vn.bluemoon.temporaryrecord.dto.TemporaryRecordFilter;

class TemporaryRecordFilterTest {
  @Test
  void defaultOrderIsStableAndOffsetDoesNotOverflowAnInteger() {
    var filter = new TemporaryRecordFilter(Integer.MAX_VALUE, 100, null, null, null, null, null, null);
    assertThat(filter.orderBy()).isEqualTo("start_date desc, id asc");
    assertThat(filter.offset()).isEqualTo(214748364700L);
  }
}
