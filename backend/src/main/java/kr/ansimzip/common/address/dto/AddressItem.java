package kr.ansimzip.common.address.dto;

import kr.ansimzip.common.address.AddressKeys;
import kr.ansimzip.common.address.JusoClient;

/** {@code GET /addresses} 결과 한 건 (API.md 8-2). 프론트는 받은 키를 그대로 다른 API 에 다시 보낸다. */
public record AddressItem(
        String roadAddress,
        String jibunAddress,
        String zipCode,
        String buildingName,
        String admCd,
        String sigunguCd,
        String bjdongCd,
        boolean isMountain,
        String mainNo,
        String subNo,
        String pnu,
        String lawdCd,
        boolean isMultiUnitHousing) {

    public static AddressItem from(JusoClient.Row row) {
        boolean mountain = "1".equals(row.mtYn());
        String mainNo = stripLeadingZeros(row.lnbrMnnm());
        String subNo = stripLeadingZeros(row.lnbrSlno());
        return new AddressItem(
                row.roadAddr(),
                row.jibunAddr(),
                row.zipNo(),
                blankToNull(row.bdNm()),
                row.admCd(),
                AddressKeys.sigunguCd(row.admCd()),
                AddressKeys.bjdongCd(row.admCd()),
                mountain,
                mainNo,
                subNo,
                AddressKeys.pnu(row.admCd(), mountain, mainNo, subNo),
                AddressKeys.lawdCd(row.admCd()),
                // 도로명주소 bdKdcd: 1 = 공동주택(아파트·연립·다세대), 0 = 그 밖
                "1".equals(row.bdKdcd()));
    }

    private static String stripLeadingZeros(String value) {
        if (value == null || value.isBlank()) {
            return "0";
        }
        String trimmed = value.trim().replaceFirst("^0+(?=\\d)", "");
        return trimmed;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
