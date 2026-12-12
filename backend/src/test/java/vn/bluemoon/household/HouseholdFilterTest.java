package vn.bluemoon.household;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import vn.bluemoon.household.dto.HouseholdFilter;
import vn.bluemoon.household.dto.HouseholdMemberFilter;
import vn.bluemoon.household.service.HouseholdException;

class HouseholdFilterTest {
  @Test
  void householdDefaultsAndAllowlist() {
    var filter = new HouseholdFilter(0, 20, null, null, null, null, null, null);
    assertThat(filter.orderBy()).isEqualTo("h.created_at desc, h.id asc");
    assertThatThrownBy(() -> new HouseholdFilter(0, 101, null, null, null, null, null, null))
        .isInstanceOf(HouseholdException.class);
    assertThatThrownBy(() -> new HouseholdFilter(0, 20, "id,asc", null, null, null, null, null))
        .isInstanceOf(HouseholdException.class);
    assertThatThrownBy(() -> new HouseholdFilter(0, 20, null, null, "OPEN", null, null, null))
        .isInstanceOf(HouseholdException.class);
  }

  @Test
  void memberDefaultsAndDateOrdering() {
    var filter = new HouseholdMemberFilter(1, 10, null, null, null, null, null);
    assertThat(filter.orderBy()).isEqualTo("lower(m.valid_period) desc, m.id asc");
    assertThat(filter.offset()).isEqualTo(10);
    assertThatThrownBy(() -> new HouseholdMemberFilter(0, 20, null, null, null, LocalDate.of(2026, 1, 2),
        LocalDate.of(2026, 1, 2))).isInstanceOf(HouseholdException.class);
  }
}
