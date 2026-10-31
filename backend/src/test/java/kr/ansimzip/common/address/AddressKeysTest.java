package kr.ansimzip.common.address;

import static org.assertj.core.api.Assertions.assertThat;

import kr.ansimzip.common.address.dto.AddressItem;
import org.junit.jupiter.api.Test;

class AddressKeysTest {

    @Test
    void 일반_필지_pnu는_admCd_1_본번4_부번4() {
        assertThat(AddressKeys.pnu("1123011000", false, "270", "0"))
                .isEqualTo("1123011000102700000");
    }

    @Test
    void 산이면_11번째_자리가_2() {
        assertThat(AddressKeys.pnu("1123011000", true, "5", "3")).isEqualTo("1123011000200050003");
    }

    @Test
    void 부번이_있으면_뒤4자리에_들어간다() {
        assertThat(AddressKeys.pnu("1123011000", false, "264", "12"))
                .isEqualTo("1123011000102640012");
    }

    @Test
    void 앞자리_0과_빈_부번도_받는다() {
        assertThat(AddressKeys.pnu("1123011000", false, "0270", ""))
                .isEqualTo("1123011000102700000");
    }

    @Test
    void 형식이_틀리면_null() {
        assertThat(AddressKeys.pnu("11230", false, "270", "0")).isNull();
        assertThat(AddressKeys.pnu("1123011000", false, "12345", "0")).isNull();
        assertThat(AddressKeys.pnu("1123011000", false, "가", "0")).isNull();
        assertThat(AddressKeys.pnu(null, false, "270", "0")).isNull();
    }

    @Test
    void 시군구_법정동_lawdCd는_admCd를_5_5로_자른다() {
        assertThat(AddressKeys.sigunguCd("1123011000")).isEqualTo("11230");
        assertThat(AddressKeys.bjdongCd("1123011000")).isEqualTo("11000");
        assertThat(AddressKeys.lawdCd("1123011000")).isEqualTo("11230");
    }

    @Test
    void 도로명주소_한_건을_API_md_8_2_모양으로_바꾼다() {
        JusoClient.Row row =
                new JusoClient.Row(
                        "서울특별시 동대문구 이문로 107",
                        "서울특별시 동대문구 이문동 270",
                        "02450",
                        "한국외국어대학교",
                        "1123011000",
                        "0",
                        "270",
                        "0",
                        "0");

        AddressItem item = AddressItem.from(row);

        // 8-2 예시와 같은 값
        assertThat(item.pnu()).isEqualTo("1123011000102700000");
        assertThat(item.mainNo()).isEqualTo("270");
        assertThat(item.subNo()).isEqualTo("0");
        assertThat(item.sigunguCd()).isEqualTo("11230");
        assertThat(item.bjdongCd()).isEqualTo("11000");
        assertThat(item.lawdCd()).isEqualTo("11230");
        assertThat(item.isMountain()).isFalse();
        assertThat(item.isMultiUnitHousing()).isFalse();
    }

    @Test
    void 검색어_특수문자는_지우고_하이픈은_남긴다() {
        assertThat(AddressService.clean("  이문동 264-12 <script>' ")).isEqualTo("이문동 264-12 script");
    }
}
