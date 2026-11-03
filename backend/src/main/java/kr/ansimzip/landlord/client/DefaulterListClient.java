package kr.ansimzip.landlord.client;

import java.util.List;

/**
 * HUG 상습 채무불이행자 명단 (API.md 8-8). 키가 일반 유형이라 구현체는 받은 명단을 어디에도 저장하지 않는다.
 *
 * <p>명단을 믿을 수 없으면 빈 목록이 아니라 {@link DefaulterListUnavailableException} 을 던진다. 빈 목록을 돌려주면 "명단에 없음"으로
 * 보이기 때문이다.
 */
public interface DefaulterListClient {

    List<Row> fetchAll();

    /** HUG 원본 값 그대로. {@code standardDate}=STDD_DT, {@code name}=CUST_NM, {@code address}=ADDR */
    record Row(String standardDate, String name, String age, String address) {}
}
