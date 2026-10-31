package kr.ansimzip.common.address;

import java.util.List;

/**
 * {@code JUSO_API_KEY} 가 없을 때 쓰는 가짜 주소. 검색어가 주소·건물명에 들어 있으면 돌려준다. 예: "이문", "외대", "안심".
 *
 * <p>두 번째 건물은 부번이 있는 빌라 예시로 만든 가짜 데이터다(실제 건물 아님).
 */
public class FakeJusoClient implements JusoClient {

    private static final List<Row> ROWS =
            List.of(
                    new Row(
                            "서울특별시 동대문구 이문로 107",
                            "서울특별시 동대문구 이문동 270",
                            "02450",
                            "한국외국어대학교",
                            "1123011000",
                            "0",
                            "270",
                            "0",
                            "0"),
                    new Row(
                            "서울특별시 동대문구 안심로 12",
                            "서울특별시 동대문구 이문동 264-12",
                            "02451",
                            "안심빌라(가짜 데이터)",
                            "1123011000",
                            "0",
                            "264",
                            "12",
                            "1"));

    @Override
    public Page search(String keyword, int page, int size) {
        List<String> tokens = List.of(keyword.split("\\s+"));
        List<Row> matched =
                ROWS.stream()
                        .filter(
                                r ->
                                        tokens.stream()
                                                .allMatch(
                                                        t ->
                                                                (r.roadAddr()
                                                                                + " "
                                                                                + r.jibunAddr()
                                                                                + " "
                                                                                + r.bdNm()
                                                                                + " 외대")
                                                                        .contains(t)))
                        .toList();
        int from = Math.min((page - 1) * size, matched.size());
        int to = Math.min(from + size, matched.size());
        return new Page(matched.size(), matched.subList(from, to));
    }
}
