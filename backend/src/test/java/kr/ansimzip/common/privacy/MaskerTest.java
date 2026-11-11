package kr.ansimzip.common.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MaskerTest {

    @Test
    void 카톡_참여자와_국제번호는_가리고_시각은_보존한다() {
        assertThat(Masker.mask("[김안심] [오후 2:00] 잔금 2026-11-28\n[오전 10:00] +82 10-1234-5678"))
                .isEqualTo("[참여자] [오후 2:00] 잔금 2026-11-28\n[오전 10:00] [전화]");
    }

    @Test
    void 전화번호() {
        assertThat(Masker.mask("연락처 010-1234-5678 / 01098765432 / 02-123-4567"))
                .isEqualTo("연락처 [전화] / [전화] / [전화]");
    }

    @Test
    void 이메일과_주민번호() {
        assertThat(Masker.mask("a.b@test.co.kr 900101-1234567")).isEqualTo("[이메일] [주민번호]");
    }

    @Test
    void 계좌번호() {
        assertThat(Masker.mask("국민 123456-01-234567 로 보내주세요")).isEqualTo("국민 [계좌] 로 보내주세요");
    }

    @Test
    void 날짜_시각_금액은_가리지_않는다() {
        String text = "잔금은 2026-11-28 10:00, 150,000,000원, 11/28";
        assertThat(Masker.mask(text)).isEqualTo(text);
    }

    @Test
    void 사람_이름에_님_씨가_붙으면_가린다() {
        assertThat(Masker.mask("김철수님이 그러셨어요. 영희 씨도요")).isEqualTo("[이름]님이 그러셨어요. [이름] 씨도요");
    }

    @Test
    void 역할_직함은_남긴다() {
        String text = "사장님이 잔금일을 바꾸재요. 중개사님, 집주인님께 전해 주세요. 김사장님";
        assertThat(Masker.mask(text)).isEqualTo(text);
    }

    @Test
    void 휴대폰_대화_내보내기의_참여자를_가린다() {
        assertThat(Masker.mask("2026년 11월 1일 오후 2:00, 홍길동 : 잔금은 11월 28일이에요"))
                .isEqualTo("2026년 11월 1일 오후 2:00, [참여자] : 잔금은 11월 28일이에요");
        assertThat(Masker.mask("2026. 11. 1. 오후 2:00, 김 안심 : 계약금 내일 보낼게요"))
                .isEqualTo("2026. 11. 1. 오후 2:00, [참여자] : 계약금 내일 보낼게요");
        assertThat(Masker.mask("Nov 1, 2026 at 2:00 PM, John Kim : balance on 11/28"))
                .isEqualTo("Nov 1, 2026 at 2:00 PM, [참여자] : balance on 11/28");
    }

    @Test
    void PC_CSV_내보내기의_참여자를_가린다() {
        assertThat(Masker.mask("2026-11-01 14:00:00,\"홍길동\",\"잔금 11/28\""))
                .isEqualTo("2026-11-01 14:00:00,\"[참여자]\",\"잔금 11/28\"");
    }

    @Test
    void 연도_없는_보통_메시지의_콜론은_남긴다() {
        String text = "오후 2:00, 잔금 : 3억\n11월 28일 10:00, 계약금 : 500만원";
        assertThat(Masker.mask(text)).isEqualTo(text);
    }
}
