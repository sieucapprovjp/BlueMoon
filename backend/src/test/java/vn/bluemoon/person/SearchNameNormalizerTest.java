package vn.bluemoon.person;

import vn.bluemoon.person.service.SearchNameNormalizer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SearchNameNormalizerTest {

    @Test
    void shouldNormalizeVietnameseNamesCorrectly() {
        // Check with sample examples in the plan document
        assertThat(SearchNameNormalizer.normalize("Nguyễn Văn Ắt")).isEqualTo("nguyen van at");
        assertThat(SearchNameNormalizer.normalize("Đặng  Thị")).isEqualTo("dang thi");
        
        // Check characters đ/Đ and complex diacritics
        assertThat(SearchNameNormalizer.normalize("Trần Hưng Đạo")).isEqualTo("tran hung dao");
        assertThat(SearchNameNormalizer.normalize("  Phạm   Văn   Đồng  ")).isEqualTo("pham van dong");
        assertThat(SearchNameNormalizer.normalize("Ạ Ế ỉ ỗ ự")).isEqualTo("a e i o u");
    }

    @Test
    void shouldHandleNullAndEmpty() {
        assertThat(SearchNameNormalizer.normalize(null)).isNull();
        assertThat(SearchNameNormalizer.normalize("   ")).isEqualTo("");
    }
}