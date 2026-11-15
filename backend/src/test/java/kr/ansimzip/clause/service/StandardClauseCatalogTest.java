package kr.ansimzip.clause.service;

import static org.assertj.core.api.Assertions.*;

import kr.ansimzip.clause.dto.StandardClause;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class StandardClauseCatalogTest {
    StandardClause clause(String code, int order, String text, String source, String url) {
        return new StandardClause(code, order, text, source, url);
    }

    @Test
    void rejectsDamagedCatalogInsteadOfServingPartialOrFakeClauses() {
        var good = clause("VALID_CODE", 1, "원문", "출처", StandardClauseCatalog.SOURCE_URL);
        for (StandardClause[] bad :
                new StandardClause[][] {
                    null,
                    {},
                    {null},
                    {good, good},
                    {good, clause("OTHER", 1, "원문", "출처", StandardClauseCatalog.SOURCE_URL)},
                    {clause("", 1, "원문", "출처", StandardClauseCatalog.SOURCE_URL)},
                    {clause("VALID", 0, "원문", "출처", StandardClauseCatalog.SOURCE_URL)},
                    {clause("VALID", 1, " ", "출처", StandardClauseCatalog.SOURCE_URL)},
                    {clause("VALID", 1, "원문", null, StandardClauseCatalog.SOURCE_URL)},
                    {clause("VALID", 1, "원문", "출처", "javascript:alert(1)")}
                }) {
            assertThatThrownBy(() -> StandardClauseCatalog.validated(bad))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void publishedResourceKeepsOriginalBlanksAndDependentProvision() {
        var rows = new StandardClauseCatalog(JsonMapper.builder().build()).all();
        assertThat(rows)
                .extracting(StandardClause::clauseCode)
                .containsExactly(
                        "NO_NEW_MORTGAGE_UNTIL_MOVE_IN",
                        "REMEDY_FOR_NEW_MORTGAGE",
                        "UNDISCLOSED_PRIORITY_OR_TAX");
        assertThat(rows.get(0).originalText()).contains("_______년 ____월 ____일", "위 약정일자의 다음날까지");
        assertThat(rows.get(1).originalText()).contains("위 특약", "손해를 배상하여야 한다.");
        assertThat(rows.get(2).originalText()).contains("_______원", "포기하지 않고");
        assertThat(rows)
                .allSatisfy(
                        row -> {
                            assertThat(row.source()).contains("2023.10.6", "2쪽", "공공누리 제1유형");
                            assertThat(row.sourceUrl()).isEqualTo(StandardClauseCatalog.SOURCE_URL);
                        });
        assertThatThrownBy(() -> rows.clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
