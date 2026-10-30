package kr.ansimzip.common.address;

import kr.ansimzip.common.address.dto.AddressItem;
import kr.ansimzip.common.address.dto.AddressSearchResponse;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import org.springframework.stereotype.Service;

@Service
public class AddressService {

    private final JusoClient jusoClient;

    public AddressService(JusoClient jusoClient) {
        this.jusoClient = jusoClient;
    }

    public AddressSearchResponse search(String keyword, int page, int size) {
        String cleaned = clean(keyword);
        if (cleaned.length() < 2) {
            throw ApiException.invalid("keyword", Reason.OUT_OF_RANGE);
        }
        JusoClient.Page result = jusoClient.search(cleaned, page, size);
        return new AddressSearchResponse(
                result.totalCount(), result.rows().stream().map(AddressItem::from).toList());
    }

    /** 도로명주소 API 는 특수문자가 섞이면 오류(E0008~)를 낸다. 한글·영문·숫자·공백·하이픈만 남긴다("이문동 264-12" 의 하이픈은 필요). */
    static String clean(String keyword) {
        return keyword.replaceAll("[^0-9A-Za-z가-힣\\s-]", " ").replaceAll("\\s+", " ").trim();
    }
}
