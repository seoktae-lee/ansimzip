package kr.ansimzip.landlord.client;

import java.util.List;

/** HUG 키 없이 화면을 만들 때 쓰는 가짜 명단. 지어낸 값이고 실제 사람·회사가 아니다. */
public class FakeDefaulterListClient implements DefaulterListClient {

    private static final List<Row> ROWS =
            List.of(
                    new Row("20260228", "홍길동", "54", "서울특별시 은평구 불광로 1 (불광동)"),
                    new Row("20260131", "(주)예시건설 (김예시)", "0", "경기 고양시 일산동구 중앙로 1 (장항동)"));

    @Override
    public List<Row> fetchAll() {
        return ROWS;
    }
}
