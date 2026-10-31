package kr.ansimzip.common.address;

import java.util.List;

/**
 * 도로명주소 검색 API(business.juso.go.kr). 키가 없으면 {@link FakeJusoClient} 가 대신한다 — 키 없이도 화면을 만들 수 있게
 * (API.md 9장).
 */
public interface JusoClient {

    Page search(String keyword, int page, int size);

    record Page(int totalCount, List<Row> rows) {}

    /** 도로명주소 API 응답 {@code juso[]} 중 쓰는 값만. 이름은 원본 필드 그대로. */
    record Row(
            String roadAddr,
            String jibunAddr,
            String zipNo,
            String bdNm,
            String admCd,
            String mtYn,
            String lnbrMnnm,
            String lnbrSlno,
            String bdKdcd) {}
}
