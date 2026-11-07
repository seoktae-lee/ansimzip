package kr.ansimzip.registry.parser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import kr.ansimzip.common.error.ErrorCode;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.Test;

/** 등기부가 아닌 PDF 가 어떤 코드로 끝나는지 (API.md 8-7 실패 코드). 시험용 PDF 는 테스트 안에서 만든다. */
class RegistryPdfParserTest {

    @Test
    void PDF_가_아니면_REGISTRY_NOT_PDF() {
        assertCode("hello".getBytes(StandardCharsets.UTF_8), ErrorCode.REGISTRY_NOT_PDF);
    }

    @Test
    void 글자가_없으면_REGISTRY_NO_TEXT() throws IOException {
        assertCode(pdf(1, false), ErrorCode.REGISTRY_NO_TEXT);
    }

    @Test
    void 쪽수가_100쪽을_넘으면_읽기_전에_REGISTRY_NOT_REGISTRY() throws IOException {
        assertCode(pdf(RegistryPdfParser.MAX_PAGES + 1, false), ErrorCode.REGISTRY_NOT_REGISTRY);
    }

    @Test
    void 열람_암호가_걸리면_REGISTRY_PARSE_FAILED() throws IOException {
        assertCode(pdf(1, true), ErrorCode.REGISTRY_PARSE_FAILED);
    }

    @Test
    void 고유번호는_숫자만_뽑고_서로_다른_번호가_섞이면_null() {
        assertThat(
                        RegistryPdfParser.uniqueNo(
                                pages("고유번호 1101-2006-012345", "고유번호 1101-2006-012345")))
                .isEqualTo("11012006012345");
        assertThat(
                        RegistryPdfParser.uniqueNo(
                                pages("고유번호 1101-2006-012345", "고유번호 1101-2006-099999")))
                .isNull();
        assertThat(RegistryPdfParser.uniqueNo(pages("[집합건물] 가나시 다라동 1"))).isNull();
    }

    /** 쪽마다 한 줄 */
    private static List<List<PdfLine>> pages(String... lines) {
        return Arrays.stream(lines)
                .map(l -> List.of(new PdfLine(l, new boolean[l.length()], 0f, 0)))
                .toList();
    }

    private static void assertCode(byte[] pdf, ErrorCode code) {
        assertThatThrownBy(() -> RegistryPdfParser.parse(pdf))
                .isInstanceOfSatisfying(
                        RegistryParseException.class,
                        e ->
                                org.assertj.core.api.Assertions.assertThat(e.errorCode())
                                        .isEqualTo(code));
    }

    private static byte[] pdf(int pages, boolean withUserPassword) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            for (int i = 0; i < pages; i++) {
                doc.addPage(new PDPage());
            }
            if (withUserPassword) {
                var policy = new StandardProtectionPolicy("owner", "user", new AccessPermission());
                policy.setEncryptionKeyLength(128);
                doc.protect(policy);
            }
            var out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }
}
