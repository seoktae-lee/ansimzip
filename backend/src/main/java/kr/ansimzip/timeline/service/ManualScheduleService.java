package kr.ansimzip.timeline.service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import kr.ansimzip.common.time.ClockConfig;
import kr.ansimzip.contract.domain.Contract;
import kr.ansimzip.contract.repository.ContractRepository;
import kr.ansimzip.timeline.domain.TimelineEvent;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.dto.ManualScheduleResponse.*;
import kr.ansimzip.timeline.repository.TimelineEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ManualScheduleService {
    private final ContractRepository contracts;
    private final TimelineEventRepository events;
    private final Clock clock;

    public ManualScheduleService(
            ContractRepository contracts, TimelineEventRepository events, Clock clock) {
        this.contracts = contracts;
        this.events = events;
        this.clock = clock;
    }

    // 타임라인이 자주 부르는 조회라 잠금으로 저장을 기다리게 하지 않는다. 계약과 일정은 같은 시점의 값을 읽는다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ManualScheduleResponse get(long userId) {
        return response(
                contracts.findByUserId(userId).orElse(null),
                events.findByUserIdAndSourceOrderBySortOrderAscIdAsc(userId, "USER"));
    }

    @Transactional
    public ManualScheduleResponse put(long userId, ManualScheduleRequest input) {
        lock(userId);
        Contract contract =
                contracts.findByUserId(userId).orElseGet(() -> Contract.forUser(userId));
        if (input.revision() == null || input.revision() != contract.getRevision())
            throw new ApiException(ErrorCode.SCHEDULE_CHANGED);
        LocalDate down = date(input.downPaymentDate(), "downPaymentDate");
        LocalDate balance = date(input.balanceDate(), "balanceDate");
        LocalDate fee = date(input.brokerFeeDate(), "brokerFeeDate");
        LocalDate registry = date(input.registryCheckDate(), "registryCheckDate");
        LocalTime downTime = time(input.downPaymentTime(), "downPaymentTime");
        if (downTime != null && down == null)
            throw ApiException.invalid("downPaymentDate", Reason.REQUIRED);
        if (down != null && balance != null && balance.isBefore(down))
            throw ApiException.invalid("balanceDate", Reason.OUT_OF_RANGE);
        if (balance != null
                && contract.getLeaseEndDate() != null
                && !contract.getLeaseEndDate().isAfter(balance))
            throw ApiException.invalid("balanceDate", Reason.OUT_OF_RANGE);
        // 계약일이 종료일보다 늦으면 보증보험 중간일이 뒤집힌 기간으로 계산된다(내계약 PATCH 와 같은 규칙).
        if (down != null
                && contract.getLeaseEndDate() != null
                && !contract.getLeaseEndDate().isAfter(down))
            throw ApiException.invalid("downPaymentDate", Reason.OUT_OF_RANGE);
        List<TimelineEvent> replacement = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        if (input.extras() == null || input.extras().size() > 100)
            throw ApiException.invalid("extras", Reason.OUT_OF_RANGE);
        for (int i = 0; i < input.extras().size(); i++) {
            ManualScheduleRequest.Extra extra = input.extras().get(i);
            String field = "extras[" + i + "]";
            if (extra == null
                    || extra.id() == null
                    || !extra.id().matches("[A-Za-z0-9:_-]{1,100}")
                    || !keys.add(extra.id())
                    || extra.kind() == null)
                throw ApiException.invalid(field, Reason.INVALID_FORMAT);
            String title = extra.title() == null ? "" : extra.title().strip();
            if (title.isBlank()) throw ApiException.invalid(field + ".title", Reason.REQUIRED);
            if (title.codePointCount(0, title.length()) > 30)
                throw ApiException.invalid(field + ".title", Reason.TOO_LONG);
            LocalDate day = date(extra.date(), field + ".date");
            if (day == null) throw ApiException.invalid(field + ".date", Reason.REQUIRED);
            replacement.add(
                    TimelineEvent.user(
                            userId,
                            extra.id(),
                            extra.kind(),
                            title,
                            day,
                            time(extra.time(), field + ".time"),
                            i));
        }
        // 유니크 제약은 출처를 가리지 않는다. 다른 출처가 쓰는 키는 저장 때 500 이 되기 전에 400 으로 돌려준다.
        if (!keys.isEmpty())
            for (TimelineEvent used : events.findByUserIdAndClientKeyIn(userId, keys))
                if (!"USER".equals(used.getSource()))
                    throw ApiException.invalid(
                            "extras[" + extraIndex(input, used.getClientKey()) + "]",
                            Reason.INVALID_FORMAT);
        // 모든 검증을 통과한 뒤 한 트랜잭션에서 교체한다. 다른 출처는 지우지 않는다.
        contract.replaceDates(
                down,
                downTime,
                balance,
                fee,
                registry,
                OffsetDateTime.now(clock.withZone(ClockConfig.SEOUL))
                        .truncatedTo(ChronoUnit.MICROS));
        contracts.saveAndFlush(contract);
        Map<String, TimelineEvent> previous = new HashMap<>();
        for (TimelineEvent existing :
                events.findByUserIdAndSourceOrderBySortOrderAscIdAsc(userId, "USER"))
            previous.put(existing.clientIdentity(), existing);
        List<TimelineEvent> merged = new ArrayList<>();
        for (TimelineEvent next : replacement) {
            TimelineEvent existing = previous.remove(next.getClientKey());
            if (existing == null) merged.add(next);
            else {
                existing.replaceFrom(next);
                merged.add(existing);
            }
        }
        events.deleteAll(previous.values());
        events.flush();
        events.saveAllAndFlush(merged);
        return response(contract, merged);
    }

    private static int extraIndex(ManualScheduleRequest input, String key) {
        for (int i = 0; i < input.extras().size(); i++)
            if (key.equals(input.extras().get(i).id())) return i;
        throw new IllegalStateException();
    }

    private void lock(long userId) {
        contracts.lockUser(userId).orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED));
    }

    static LocalDate date(String value, String field) {
        if (value == null) return null;
        try {
            if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw new IllegalArgumentException();
            LocalDate parsed = LocalDate.parse(value);
            if (parsed.getYear() < 1) throw new IllegalArgumentException();
            return parsed;
        } catch (RuntimeException error) {
            throw ApiException.invalid(field, Reason.INVALID_FORMAT);
        }
    }

    static LocalTime time(String value, String field) {
        if (value == null) return null;
        if (!value.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]"))
            throw ApiException.invalid(field, Reason.INVALID_FORMAT);
        return LocalTime.parse(value);
    }

    private ManualScheduleResponse response(Contract contract, List<TimelineEvent> extras) {
        LocalDate today = LocalDate.now(clock.withZone(ClockConfig.SEOUL));
        LocalDate down = contract == null ? null : contract.getDownPaymentDate();
        LocalDate balance = contract == null ? null : contract.getBalanceDate();
        LocalDate fee = contract == null ? null : contract.getBrokerFeeDate();
        LocalDate registry = contract == null ? null : contract.getRegistryCheckDate();
        LocalTime downTime = contract == null ? null : contract.getDownPaymentTime();
        List<Item> items = new ArrayList<>();
        add(
                items,
                "CONTRACT:DOWN_PAYMENT",
                "DOWN_PAYMENT",
                "CONTRACT",
                null,
                down,
                downTime,
                today);
        add(items, "CONTRACT:BALANCE", "BALANCE", "CONTRACT", null, balance, null, today);
        add(items, "CONTRACT:BROKER_FEE", "BROKER_FEE", "CONTRACT", null, fee, null, today);
        add(items, "CONTRACT:REGISTRY_CHECK", "OTHER", "CONTRACT", "등기부 확인", registry, null, today);
        List<ManualScheduleRequest.Extra> rows = new ArrayList<>();
        for (TimelineEvent extra : extras) {
            add(
                    items,
                    "EVENT:" + extra.getId(),
                    extra.getEventType(),
                    "USER",
                    extra.getTitle(),
                    extra.getDate(),
                    extra.getTime(),
                    today);
            rows.add(
                    new ManualScheduleRequest.Extra(
                            extra.clientIdentity(),
                            extra.editKind(),
                            extra.getTitle(),
                            string(extra.getDate()),
                            timeString(extra.getTime())));
        }
        return new ManualScheduleResponse(
                contract == null ? 0 : contract.getRevision(),
                string(today),
                contract == null
                        ? null
                        : contract.getUpdatedAt().withOffsetSameInstant(ZoneOffset.ofHours(9)),
                string(down),
                timeString(downTime),
                string(balance),
                string(fee),
                string(registry),
                List.copyOf(rows),
                boundary(down, today),
                boundary(balance, today),
                List.copyOf(items));
    }

    public static Boundary boundary(LocalDate date, LocalDate today) {
        return new Boundary(
                string(date), date == null ? null : ChronoUnit.DAYS.between(today, date));
    }

    private static void add(
            List<Item> items,
            String id,
            String type,
            String source,
            String title,
            LocalDate date,
            LocalTime time,
            LocalDate today) {
        if (date == null) return;
        items.add(
                new Item(
                        id,
                        type,
                        source,
                        title,
                        string(date),
                        timeString(time),
                        ChronoUnit.DAYS.between(today, date),
                        date.isBefore(today) ? new Flag("PAST_DATE") : null));
    }

    private static String string(LocalDate date) {
        return date == null ? null : date.toString();
    }

    private static String timeString(LocalTime time) {
        return time == null ? null : time.format(DateTimeFormatter.ofPattern("HH:mm"));
    }
}
