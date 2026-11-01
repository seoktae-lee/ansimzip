package kr.ansimzip.timeline.service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.time.ClockConfig;
import kr.ansimzip.contract.domain.Contract;
import kr.ansimzip.contract.repository.ContractRepository;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.dto.ManualScheduleResponse.*;
import kr.ansimzip.timeline.dto.TimelineResponse.*;
import kr.ansimzip.timeline.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class TimelineService {
    public static final List<TaskCode> DURING =
            List.of(
                    TaskCode.LANDLORD_IDENTITY,
                    TaskCode.PROXY_CHECK,
                    TaskCode.AGENT_LICENSE,
                    TaskCode.CONTRACT_LEDGER_MATCH,
                    TaskCode.STANDARD_CLAUSE);
    private final ContractRepository contracts;
    private final TimelineEventRepository events;
    private final TaskStatusRepository statuses;
    private final UserRepository users;
    private final Clock clock;

    public TimelineService(
            ContractRepository contracts,
            TimelineEventRepository events,
            TaskStatusRepository statuses,
            UserRepository users,
            Clock clock) {
        this.contracts = contracts;
        this.events = events;
        this.statuses = statuses;
        this.users = users;
        this.clock = clock;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TimelineResponse during(Long userId) {
        LocalDate today = LocalDate.now(clock.withZone(ClockConfig.SEOUL));
        Contract contract = null;
        Map<TaskCode, TaskStatus> stored = new EnumMap<>(TaskCode.class);
        List<TimelineEvent> rows = List.of();
        if (userId != null) {
            if (!users.existsById(userId)) throw new ApiException(ErrorCode.AUTH_REQUIRED);
            contract = contracts.findByUserId(userId).orElse(null);
            for (var value : statuses.findAll(userId)) stored.put(value.taskCode(), value.status());
            rows = events.findByUserIdOrderByDateAscIdAsc(userId);
        }
        LocalDate start = contract == null ? null : contract.getContractDate();
        LocalDate end = contract == null ? null : contract.getBalanceDate();
        var tasks = new ArrayList<Task>();
        for (int i = 0; i < DURING.size(); i++)
            tasks.add(
                    new Task(
                            DURING.get(i),
                            i + 1,
                            stored.getOrDefault(DURING.get(i), TaskStatus.TODO),
                            true,
                            string(start),
                            days(start, today),
                            null,
                            null,
                            null));
        int done = (int) tasks.stream().filter(t -> t.status() == TaskStatus.DONE).count();
        var next =
                tasks.stream()
                        .filter(t -> t.status() == TaskStatus.TODO)
                        .findFirst()
                        .map(t -> new Next(t.taskCode(), "DURING", t.dDay()))
                        .orElse(null);
        var items = new ArrayList<Item>();
        if (contract != null) {
            add(
                    items,
                    "CONTRACT:DOWN_PAYMENT",
                    "DOWN_PAYMENT",
                    "CONTRACT",
                    null,
                    contract.getDownPaymentDate(),
                    contract.getDownPaymentTime(),
                    today);
            add(items, "CONTRACT:BALANCE", "BALANCE", "CONTRACT", null, end, null, today);
            add(
                    items,
                    "CONTRACT:BROKER_FEE",
                    "BROKER_FEE",
                    "CONTRACT",
                    null,
                    contract.getBrokerFeeDate(),
                    null,
                    today);
            add(
                    items,
                    "CONTRACT:REGISTRY_CHECK",
                    "OTHER",
                    "CONTRACT",
                    "등기부 확인",
                    contract.getRegistryCheckDate(),
                    null,
                    today);
        }
        for (var event : rows)
            add(
                    items,
                    "EVENT:" + event.getId(),
                    event.getEventType(),
                    event.getSource(),
                    event.getTitle(),
                    event.getDate(),
                    event.getTime(),
                    today);
        var filtered =
                items.stream()
                        .filter(e -> includes(LocalDate.parse(e.date()), start, end))
                        .sorted(
                                Comparator.comparing(Item::date)
                                        .thenComparing(
                                                Item::time,
                                                Comparator.nullsFirst(Comparator.naturalOrder()))
                                        .thenComparing(Item::id))
                        .toList();
        return new TimelineResponse(
                today.toString(),
                currentPhase(start, end, today),
                "DURING",
                done,
                5,
                next,
                List.copyOf(tasks),
                filtered,
                ManualScheduleService.boundary(start, today),
                ManualScheduleService.boundary(end, today));
    }

    static boolean includes(LocalDate day, LocalDate start, LocalDate end) {
        return (start == null || !day.isBefore(start)) && (end == null || day.isBefore(end));
    }

    static String currentPhase(LocalDate start, LocalDate end, LocalDate today) {
        if (start == null || today.isBefore(start)) return "BEFORE";
        return end != null && !today.isBefore(end) ? "AFTER" : "DURING";
    }

    private static String string(LocalDate day) {
        return day == null ? null : day.toString();
    }

    private static Long days(LocalDate day, LocalDate today) {
        return day == null ? null : ChronoUnit.DAYS.between(today, day);
    }

    private static void add(
            List<Item> items,
            String id,
            String type,
            String source,
            String title,
            LocalDate day,
            LocalTime time,
            LocalDate today) {
        if (day != null)
            items.add(
                    new Item(
                            id,
                            type,
                            source,
                            title,
                            day.toString(),
                            time == null ? null : time.format(DateTimeFormatter.ofPattern("HH:mm")),
                            days(day, today),
                            day.isBefore(today) ? new Flag("PAST_DATE") : null));
    }
}
