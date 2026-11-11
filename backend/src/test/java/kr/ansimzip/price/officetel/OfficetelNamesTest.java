package kr.ansimzip.price.officetel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 적재와 조회가 같은 규칙을 쓰는지 (API.md 8-9 이름 정규화) */
class OfficetelNamesTest {

    @Test
    void 호는_제_호_층_앞의_0을_뗀다() {
        assertThat(OfficetelNames.ho(" 제 1204 호")).isEqualTo("1204");
        assertThat(OfficetelNames.ho("12층101호")).isEqualTo("101");
        assertThat(OfficetelNames.ho("0101")).isEqualTo("101");
        assertThat(OfficetelNames.ho("a-101")).isEqualTo("A-101");
        assertThat(OfficetelNames.ho("1301-1")).isEqualTo("1301-1");
        assertThat(OfficetelNames.ho(null)).isEmpty();
    }

    @Test
    void 동은_단일과_빼기를_빈_값으로_본다() {
        assertThat(OfficetelNames.dong("1(단일)")).isEmpty();
        assertThat(OfficetelNames.dong("-")).isEmpty();
        assertThat(OfficetelNames.dong("주건축물제1동")).isEqualTo("1");
        assertThat(OfficetelNames.dong("제 101 동")).isEqualTo("101");
        assertThat(OfficetelNames.dong("b동")).isEqualTo("B");
        assertThat(OfficetelNames.dong("")).isEmpty();
    }

    @Test
    void 건물명은_띄어쓰기와_대소문자를_무시한다() {
        assertThat(OfficetelNames.name("역삼 래미안 Tower")).isEqualTo("역삼래미안TOWER");
    }

    @Test
    void 파일_지번으로_19자리_pnu를_만든다() {
        assertThat(OfficetelNames.pnu("1168010100", "일반지번", "0705", "0001"))
                .isEqualTo("1168010100107050001");
        assertThat(OfficetelNames.pnu("1168010100", "산", "12", ""))
                .isEqualTo("1168010100200120000");
        // 가,확정예정지번이나 글자가 섞인 번지는 지번으로 찾지 않는다
        assertThat(OfficetelNames.pnu("1168010100", "가,확정예정지번", "0705", "0001")).isNull();
        assertThat(OfficetelNames.pnu("1168010100", "일반지번", "70가", "0001")).isNull();
    }
}
