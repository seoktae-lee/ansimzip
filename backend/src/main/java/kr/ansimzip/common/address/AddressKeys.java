package kr.ansimzip.common.address;

/**
 * 도로명주소 결과에서 공공 API 요청 키를 만든다 (API.md 4-2). 공시가격·실거래·건축물대장·등기부가 모두 이 값을 쓰므로 여기서만 만든다.
 *
 * <p>pnu 는 <b>지번</b> 본번·부번({@code lnbrMnnm}·{@code lnbrSlno})으로 만든다. 도로명 건물번호({@code buldMnnm})를
 * 넣으면 엉뚱한 필지가 조회된다.
 */
public final class AddressKeys {

    private AddressKeys() {}

    /**
     * {@code admCd}(10) + 산 여부(산 2 / 일반 1) + 본번 4자리 + 부번 4자리 = 19자리. 입력이 형식에 안 맞으면 null — 잘못된 pnu 로
     * 조회하는 것보다 "조회 불가"가 낫다.
     */
    public static String pnu(String admCd, boolean isMountain, String mainNo, String subNo) {
        if (admCd == null || !admCd.matches("\\d{10}")) {
            return null;
        }
        Integer main = lotNumber(mainNo);
        Integer sub = subNo == null || subNo.isBlank() ? Integer.valueOf(0) : lotNumber(subNo);
        if (main == null || sub == null) {
            return null;
        }
        return admCd + (isMountain ? "2" : "1") + String.format("%04d%04d", main, sub);
    }

    /** 실거래가 API 의 {@code LAWD_CD} = 시군구 코드 5자리 */
    public static String lawdCd(String admCd) {
        return sigunguCd(admCd);
    }

    public static String sigunguCd(String admCd) {
        return admCd == null || admCd.length() != 10 ? null : admCd.substring(0, 5);
    }

    public static String bjdongCd(String admCd) {
        return admCd == null || admCd.length() != 10 ? null : admCd.substring(5);
    }

    /** "0270" 같은 앞자리 0도 받는다. 0~9999 밖이면 null */
    private static Integer lotNumber(String value) {
        if (value == null || !value.trim().matches("\\d{1,4}")) {
            return null;
        }
        return Integer.valueOf(value.trim());
    }
}
