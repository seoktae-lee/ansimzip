package kr.ansimzip.price.controller;

import java.math.BigDecimal;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.FieldErrorDto;
import kr.ansimzip.price.domain.HouseType;
import kr.ansimzip.price.dto.HousingPriceResponse;
import kr.ansimzip.price.service.HousingPriceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 계약 전 2번 공시가격 · 보증금 비율 (API.md 8-9). 로그인 없이 된다. */
@RestController
@RequestMapping("/api/v1/housing-prices")
public class HousingPriceController {

    private final HousingPriceService service;

    public HousingPriceController(HousingPriceService service) {
        this.service = service;
    }

    @GetMapping
    public HousingPriceResponse lookup(
            @RequestParam String houseType,
            @RequestParam String pnu,
            @RequestParam String lawdCd,
            @RequestParam String jibunAddress,
            @RequestParam(required = false) String dong,
            @RequestParam String ho,
            @RequestParam long deposit,
            @RequestParam(required = false) BigDecimal exclusiveArea,
            @RequestParam(required = false) String buildingName,
            @RequestParam(required = false) String unitId) {
        HouseType type = parseType(houseType);
        if (!pnu.matches("\\d{19}")) {
            throw ApiException.invalid("pnu", FieldErrorDto.Reason.INVALID_FORMAT);
        }
        if (!lawdCd.matches("\\d{5}")) {
            throw ApiException.invalid("lawdCd", FieldErrorDto.Reason.INVALID_FORMAT);
        }
        String hoValue = ho.trim().replaceAll("호$", "");
        // 브이월드 hoNm 은 숫자만 받는다 ("1103호"는 0건). 오피스텔 기준시가 파일은 "A-101"처럼 글자가 섞인 호가 있다
        String hoPattern = type == HouseType.OFFICETEL ? "[0-9A-Za-z가-힣\\-]{1,20}" : "\\d{1,6}";
        if (!hoValue.matches(hoPattern)) {
            throw ApiException.invalid("ho", FieldErrorDto.Reason.INVALID_FORMAT);
        }
        if (deposit <= 0) {
            throw ApiException.invalid("deposit", FieldErrorDto.Reason.OUT_OF_RANGE);
        }
        if (buildingName != null && buildingName.length() > 200) {
            throw ApiException.invalid("buildingName", FieldErrorDto.Reason.INVALID_FORMAT);
        }
        Long unit = null;
        if (unitId != null && !unitId.isBlank()) {
            // 오피스텔 후보(candidates)에서 고른 값만 받는다
            if (type != HouseType.OFFICETEL || !unitId.matches("\\d{1,18}")) {
                throw ApiException.invalid("unitId", FieldErrorDto.Reason.INVALID_FORMAT);
            }
            unit = Long.parseLong(unitId);
        }
        return service.lookup(
                new HousingPriceService.Query(
                        type,
                        pnu,
                        lawdCd,
                        jibunAddress,
                        dong,
                        hoValue,
                        deposit,
                        exclusiveArea,
                        buildingName,
                        unit));
    }

    private static HouseType parseType(String value) {
        try {
            return HouseType.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw ApiException.invalid("houseType", FieldErrorDto.Reason.INVALID_FORMAT);
        }
    }
}
