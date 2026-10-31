package kr.ansimzip.common.address;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import kr.ansimzip.common.address.JusoApiClient.JusoResponse;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import org.junit.jupiter.api.Test;

class JusoApiClientTest {

    private static JusoResponse response(
            String errorCode, String total, List<JusoClient.Row> rows) {
        return new JusoResponse(
                new JusoResponse.Results(new JusoResponse.Common(errorCode, "msg", total), rows));
    }

    @Test
    void 정상_응답() {
        JusoClient.Row row =
                new JusoClient.Row(
                        "road", "jibun", "02450", "", "1123011000", "0", "270", "0", "0");
        JusoClient.Page page = JusoApiClient.toPage(response("0", "1", List.of(row)));
        assertThat(page.totalCount()).isEqualTo(1);
        assertThat(page.rows()).containsExactly(row);
    }

    @Test
    void 검색어_오류는_장애가_아니라_빈_결과() {
        JusoClient.Page page = JusoApiClient.toPage(response("E0006", "0", null));
        assertThat(page.totalCount()).isZero();
        assertThat(page.rows()).isEmpty();
    }

    @Test
    void 키_오류는_EXTERNAL_API_FAILED() {
        assertThatThrownBy(() -> JusoApiClient.toPage(response("E0001", "0", null)))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_FAILED);
    }
}
