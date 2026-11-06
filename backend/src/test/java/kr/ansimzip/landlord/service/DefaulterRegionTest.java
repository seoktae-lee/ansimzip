package kr.ansimzip.landlord.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class DefaulterRegionTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "서울특별시 은평구 통일로 1 (불광동)|서울특별시 은평구 불광동",
                "서울 은평구 통일로 1, 2층 (불광동, 예시빌라)|서울 은평구 불광동",
                "경기 고양시 일산동구 중앙로 1 (장항동)|경기 고양시 일산동구 장항동",
                "서울 은평구 불광동 1-2 예시빌라 301호|서울 은평구 불광동",
                "경기 화성시 봉담읍 상리 1|경기 화성시 봉담읍",
                "경남 함양군 함양읍 용평리 1|경남 함양군 함양읍",
                "서울 강남구 역삼1동 1|서울 강남구 역삼1동",
                "부산 서구 동대신동2가 1|부산 서구 동대신동2가",
                "세종 아름동 1|세종 아름동",
                // 건물 동은 읍·면·동이 아니다
                "서울 은평구 통일로 1 10동 101호|서울 은평구",
                "서울 은평구 통일로 1 나동 101호|서울 은평구",
                "서울 은평구 통일로 1 (10동)|서울 은평구",
                // 괄호 안이 건물 이름이면 시·군·구까지만
                "서울 은평구 통일로 1 (예시아파트)|서울 은평구",
                "서울 은평구 통일로 1 (예시 아파트, 불광동)|서울 은평구",
            })
    void 상세_주소를_빼고_읍면동까지만_남긴다(String address, String expected) {
        assertThat(DefaulterRegion.of(address)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void 주소가_비면_null(String address) {
        assertThat(DefaulterRegion.of(address)).isNull();
    }

    @Test
    void 번지와_호수는_결과에_들어가지_않는다() {
        assertThat(DefaulterRegion.of("서울 은평구 통일로 684-1 2층 201호 (불광동, 예시빌라)"))
                .doesNotContain("684")
                .doesNotContain("201")
                .doesNotContain("예시빌라");
    }
}
