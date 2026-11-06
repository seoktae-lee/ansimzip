package kr.ansimzip.landlord.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.text.Normalizer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DefaulterNameMatcherTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "홍길동|홍길동",
                "홍 길 동|홍길동",
                "홍길동|홍 길동",
                "회사|(주)회사 (대표자)",
                "대표자|(주)회사 (대표자)",
                "회사|회사(주) (대표자)",
                "회사|(유)회사 (대표자)",
                "회사|회사 (대표자)",
                "대표자|회사 (대표자)",
                "대표A|(주)회사 (대표A, 대표B)",
                "대표B|(주)회사 (대표A, 대표B)",
                "회사|(주)회사",
                "회사|회사(-)",
                "회사|(주) 회사 (대표자)",
                "회사|회사 (주) (대표자)",
                "큰 회사|큰 회사 (대표자)",
                "(주)회사|(주)회사 (대표자)",
                "회사(주)|(주)회사",
                "(주)회사 (대표자)|(주)회사 (대표자)",
            })
    void 같은_이름으로_본다(String input, String customerName) {
        assertThat(DefaulterNameMatcher.matches(input, customerName)).isTrue();
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "홍길순|홍길동",
                "홍길|홍길동",
                "주|(주)회사 (대표자)",
                "유|(유)회사 (대표자)",
                "-|회사(-)",
                "대표|(주)회사 (대표자)",
                "회|(주)회사",
            })
    void 다른_이름으로_본다(String input, String customerName) {
        assertThat(DefaulterNameMatcher.matches(input, customerName)).isFalse();
    }

    @org.junit.jupiter.api.Test
    void 맥에서_입력한_분리형_한글도_같은_이름이다() {
        String decomposed = Normalizer.normalize("홍길동", Normalizer.Form.NFD);
        assertThat(DefaulterNameMatcher.matches(decomposed, "홍길동")).isTrue();
    }

    @org.junit.jupiter.api.Test
    void 형태_표시뿐인_입력은_아무것도_찾지_않는다() {
        assertThat(DefaulterNameMatcher.matches("(주)", "(주)회사")).isFalse();
    }
}
