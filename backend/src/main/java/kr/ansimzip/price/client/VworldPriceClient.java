package kr.ansimzip.price.client;

import java.util.List;

/** 브이월드 공동주택가격속성조회 (API.md 8-9). */
public interface VworldPriceClient {

    /**
     * @param dongNm null 이면 보내지 않는다(동 없는 건물)
     * @param hoNm 숫자만
     */
    Result fetch(String pnu, String dongNm, String hoNm);

    enum Status {
        FOUND,
        NOT_FOUND,
        UNAVAILABLE
    }

    record Result(Status status, List<Row> rows) {
        public static Result unavailable() {
            return new Result(Status.UNAVAILABLE, List.of());
        }
    }

    /**
     * @param lastUpdtDt 같은 연도가 두 줄 올 때 늦은 줄을 쓴다
     */
    record Row(long price, int stdrYear, String dongNm, String hoNm, String lastUpdtDt) {}
}
