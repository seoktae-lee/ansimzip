package kr.ansimzip.contract.service;

import java.math.BigInteger;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Pattern;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import kr.ansimzip.common.time.ClockConfig;
import kr.ansimzip.contract.domain.Contract;
import kr.ansimzip.contract.dto.ContractResponse;
import kr.ansimzip.contract.dto.ContractResponse.Address;
import kr.ansimzip.contract.repository.ContractRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ContractService {
    static final Set<String> HOUSE_TYPES = Set.of("VILLA", "OFFICETEL", "APARTMENT", "HOUSE");
    static final Set<String> LEASE_TYPES = Set.of("JEONSE", "MONTHLY");
    static final long MAX_AMOUNT = 100_000_000_000L;
    static final Set<String> EDITABLE =
            Set.of(
                    "houseType",
                    "leaseType",
                    "deposit",
                    "monthlyRent",
                    "moveInDate",
                    "leaseEndDate",
                    "address");
    // 주소 검색(8-2) 결과를 그대로 보내도 되도록 받되, admCd·pnu에서 다시 만들 수 있어 저장하지 않는다.
    static final Set<String> ADDRESS_IGNORED =
            Set.of(
                    "zipCode",
                    "buildingName",
                    "sigunguCd",
                    "bjdongCd",
                    "isMountain",
                    "mainNo",
                    "subNo",
                    "lawdCd",
                    "isMultiUnitHousing");
    private static final Pattern DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern ADM_CD = Pattern.compile("\\d{10}");
    private static final Pattern PNU = Pattern.compile("\\d{19}");
    // 오피스텔 "A-101"도 받는다(3장·8-9). 숫자만인지는 조회 API가 각자 검사한다.
    private static final Pattern HO = Pattern.compile("[가-힣A-Za-z0-9-]{1,20}");

    private final ContractRepository contracts;
    private final JsonMapper json;
    private final Clock clock;

    public ContractService(ContractRepository contracts, JsonMapper json, Clock clock) {
        this.contracts = contracts;
        this.json = json;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ContractResponse get(long userId) {
        return response(contracts.findByUserId(userId).orElse(null));
    }

    @Transactional
    public ContractResponse patch(long userId, JsonNode body) {
        if (body == null || !body.isObject())
            throw ApiException.invalid("body", Reason.INVALID_FORMAT);
        // 검증을 잠금보다 먼저 해서 틀린 요청이 다른 저장을 기다리게 하지 않는다.
        var errors = new ArrayList<FieldErrorDto>();
        for (String key : body.propertyNames())
            if (!EDITABLE.contains(key)) errors.add(new FieldErrorDto(key, Reason.INVALID_FORMAT));
        String houseType =
                body.has("houseType") ? choice(body, "houseType", HOUSE_TYPES, errors) : null;
        String leaseType =
                body.has("leaseType") ? choice(body, "leaseType", LEASE_TYPES, errors) : null;
        Long deposit = body.has("deposit") ? amount(body, "deposit", errors) : null;
        Long rent = body.has("monthlyRent") ? amount(body, "monthlyRent", errors) : null;
        LocalDate moveIn = body.has("moveInDate") ? date(body, "moveInDate", errors) : null;
        LocalDate leaseEnd = body.has("leaseEndDate") ? date(body, "leaseEndDate", errors) : null;
        String address = body.has("address") ? address(body.get("address"), errors) : null;
        if (!errors.isEmpty())
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "입력값을 확인해 주세요", errors);

        contracts.lockUser(userId).orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED));
        var contract = contracts.findByUserId(userId).orElseGet(() -> Contract.forUser(userId));
        LocalDate end = body.has("leaseEndDate") ? leaseEnd : contract.getLeaseEndDate();
        // 보낸 경우만 검사한다. 일정 날짜가 수동 일정에서 바뀌어 생긴 기존 불일치로 다른 칸 저장까지 막지 않는다.
        // 계약일보다 앞서면 보증보험 중간 날짜가 뒤집힌 기간으로 계산된다.
        if (body.has("leaseEndDate")
                && end != null
                && (notAfter(end, contract.getContractDate())
                        || notAfter(end, contract.getBalanceDate())))
            throw ApiException.invalid("leaseEndDate", Reason.OUT_OF_RANGE);
        String lease = body.has("leaseType") ? leaseType : contract.getLeaseType();
        Long monthly = body.has("monthlyRent") ? rent : contract.getMonthlyRent();
        // 전세로 바꾸면 이전 월세를 지운다. 남겨 두면 임대차 신고 대상이 월세 기준으로 잘못 판정된다.
        if ("JEONSE".equals(lease)) {
            if (body.has("monthlyRent") && rent != null && rent > 0)
                throw ApiException.invalid("monthlyRent", Reason.OUT_OF_RANGE);
            monthly = null;
        }
        boolean changed =
                contract.applyDetails(
                        body.has("houseType") ? houseType : contract.getHouseType(),
                        lease,
                        body.has("deposit") ? deposit : contract.getDeposit(),
                        monthly,
                        body.has("address") ? address : contract.getAddress(),
                        body.has("moveInDate") ? moveIn : contract.getMoveInDate(),
                        end,
                        OffsetDateTime.now(clock.withZone(ClockConfig.SEOUL)));
        if (changed) contracts.saveAndFlush(contract);
        return response(contract.getId() == null ? null : contract);
    }

    private ContractResponse response(Contract c) {
        String phase =
                Contract.phaseOf(
                        c == null ? null : c.getContractDate(),
                        c == null ? null : c.getBalanceDate(),
                        LocalDate.now(clock.withZone(ClockConfig.SEOUL)));
        if (c == null)
            return new ContractResponse(
                    null, null, null, null, null, null, null, null, null, null, null, null, null,
                    phase, null);
        return new ContractResponse(
                c.getHouseType(),
                c.getLeaseType(),
                c.getDeposit(),
                c.getMonthlyRent(),
                c.getAddress() == null ? null : json.readValue(c.getAddress(), Address.class),
                string(c.getContractDate()),
                string(c.getDownPaymentDate()),
                string(c.getInterimPaymentDate()),
                string(c.getBalanceDate()),
                string(c.getMoveInDate()),
                string(c.getMoveInReportDate()),
                string(c.getBrokerFeeDate()),
                string(c.getLeaseEndDate()),
                phase,
                c.getUpdatedAt());
    }

    private static String choice(
            JsonNode body, String key, Set<String> allowed, List<FieldErrorDto> errors) {
        var node = body.get(key);
        if (node.isNull()) return null;
        if (node.isString() && allowed.contains(node.asString())) return node.asString();
        errors.add(new FieldErrorDto(key, Reason.INVALID_FORMAT));
        return null;
    }

    private static Long amount(JsonNode body, String key, List<FieldErrorDto> errors) {
        var node = body.get(key);
        if (node.isNull()) return null;
        // 1.0·"1000"·true 를 금액으로 받아 주지 않는다.
        if (!node.isIntegralNumber()) {
            errors.add(new FieldErrorDto(key, Reason.INVALID_FORMAT));
            return null;
        }
        BigInteger value = node.bigIntegerValue();
        if (value.signum() < 0 || value.compareTo(BigInteger.valueOf(MAX_AMOUNT)) > 0) {
            errors.add(new FieldErrorDto(key, Reason.OUT_OF_RANGE));
            return null;
        }
        return value.longValue();
    }

    private static LocalDate date(JsonNode body, String key, List<FieldErrorDto> errors) {
        var node = body.get(key);
        if (node.isNull()) return null;
        if (node.isString() && DATE.matcher(node.asString()).matches()) {
            try {
                return LocalDate.parse(node.asString());
            } catch (DateTimeParseException ignored) {
                // 2026-02-30 같은 없는 날짜는 아래에서 형식 오류로 돌려준다.
            }
        }
        errors.add(new FieldErrorDto(key, Reason.INVALID_FORMAT));
        return null;
    }

    private String address(JsonNode node, List<FieldErrorDto> errors) {
        if (node.isNull()) return null;
        if (!node.isObject()) {
            errors.add(new FieldErrorDto("address", Reason.INVALID_FORMAT));
            return null;
        }
        int before = errors.size();
        for (String key : node.propertyNames())
            if (!ADDRESS_IGNORED.contains(key)
                    && !Set.of("roadAddress", "jibunAddress", "dong", "ho", "admCd", "pnu")
                            .contains(key))
                errors.add(new FieldErrorDto("address." + key, Reason.INVALID_FORMAT));
        String road = text(node, "roadAddress", true, 200, null, errors);
        String jibun = text(node, "jibunAddress", true, 200, null, errors);
        String admCd = text(node, "admCd", true, 10, ADM_CD, errors);
        // 주소 검색이 지번 형식 때문에 null을 줄 수 있어 선택 값이다. 없으면 pnu가 필요한 조회만 그 화면에서 막는다.
        String pnu = text(node, "pnu", false, 19, PNU, errors);
        String dong = text(node, "dong", false, 20, null, errors);
        String ho = text(node, "ho", false, 20, HO, errors);
        if (errors.size() > before) return null;
        return json.writeValueAsString(new Address(road, jibun, dong, ho, admCd, pnu));
    }

    private static String text(
            JsonNode node,
            String key,
            boolean required,
            int max,
            Pattern pattern,
            List<FieldErrorDto> errors) {
        String field = "address." + key;
        var value = node.get(key);
        if (value == null || value.isNull()) {
            if (required) errors.add(new FieldErrorDto(field, Reason.REQUIRED));
            return null;
        }
        if (!value.isString()) {
            errors.add(new FieldErrorDto(field, Reason.INVALID_FORMAT));
            return null;
        }
        String text = value.asString().strip();
        if (text.isEmpty()) {
            errors.add(
                    new FieldErrorDto(field, required ? Reason.REQUIRED : Reason.INVALID_FORMAT));
            return null;
        }
        if (text.codePointCount(0, text.length()) > max) {
            errors.add(new FieldErrorDto(field, Reason.TOO_LONG));
            return null;
        }
        if (pattern != null && !pattern.matcher(text).matches()) {
            errors.add(new FieldErrorDto(field, Reason.INVALID_FORMAT));
            return null;
        }
        return text;
    }

    private static boolean notAfter(LocalDate end, LocalDate other) {
        return other != null && !end.isAfter(other);
    }

    private static String string(LocalDate day) {
        return day == null ? null : day.toString();
    }
}
