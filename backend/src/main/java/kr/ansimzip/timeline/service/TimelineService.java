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
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Service
public class TimelineService {
    public static final List<TaskCode> BEFORE =
            List.of(
                    TaskCode.REGISTRY_BEFORE_CONTRACT,
                    TaskCode.DEPOSIT_RATIO,
                    TaskCode.RENT_CONVERSION,
                    TaskCode.DEFAULTER_LIST,
                    TaskCode.LANDLORD_TAX);
    public static final List<TaskCode> DURING =
            List.of(
                    TaskCode.LANDLORD_IDENTITY,
                    TaskCode.PROXY_CHECK,
                    TaskCode.AGENT_LICENSE,
                    TaskCode.CONTRACT_LEDGER_MATCH,
                    TaskCode.STANDARD_CLAUSE);
    public static final List<TaskCode> AFTER =
            List.of(
                    TaskCode.REGISTRY_BEFORE_BALANCE,
                    TaskCode.MOVE_IN_REPORT,
                    TaskCode.LEASE_REPORT,
                    TaskCode.REGISTRY_AFTER_MOVE_IN,
                    TaskCode.DEPOSIT_GUARANTEE,
                    TaskCode.RESIDENCE_CHANGE_REPORT);
    public static final Set<String> PHASES = Set.of("BEFORE", "DURING", "AFTER");
    private final ContractRepository contracts;
    private final TimelineEventRepository events;
    private final TaskStatusRepository statuses;
    private final UserRepository users;
    private final RegistryTaskRepository registryTasks;
    private final JsonMapper json;
    private final Clock clock;

    public TimelineService(
            ContractRepository contracts,
            TimelineEventRepository events,
            TaskStatusRepository statuses,
            UserRepository users,
            RegistryTaskRepository registryTasks,
            JsonMapper json,
            Clock clock) {
        this.contracts = contracts;
        this.events = events;
        this.statuses = statuses;
        this.users = users;
        this.registryTasks = registryTasks;
        this.json = json;
        this.clock = clock;
    }

    // 내부 호출은 프록시를 거치지 않으므로 같은 스냅샷 트랜잭션을 여기에도 건다.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TimelineResponse during(Long userId) {
        return read(userId, "DURING", null);
    }

    /** phase가 null이면 오늘 기준 현재 단계. foreigner는 비로그인일 때만 쓴다(8-4). */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TimelineResponse read(Long userId, String requested, Boolean foreigner) {
        LocalDate today = LocalDate.now(clock.withZone(ClockConfig.SEOUL));
        Contract contract = null;
        boolean isForeigner = Boolean.TRUE.equals(foreigner);
        Map<TaskCode, TaskStatus> stored = new EnumMap<>(TaskCode.class);
        List<TimelineEvent> rows = List.of();
        Map<TaskCode, Long> registryIds = Map.of();
        if (userId != null) {
            var user =
                    users.findById(userId)
                            .orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED));
            isForeigner = user.isForeigner();
            registryIds = registryTasks.latestIds(userId);
            contract = contracts.findByUserId(userId).orElse(null);
            for (var value : statuses.findAll(userId)) stored.put(value.taskCode(), value.status());
            // 계약 행이 없으면 일정도 보여 주지 않는다(8-4 "계약 없음: events []").
            if (contract != null) rows = events.findByUserIdOrderByDateAscIdAsc(userId);
        }
        LocalDate start = contract == null ? null : contract.getContractDate();
        LocalDate end = contract == null ? null : contract.getBalanceDate();
        String current = currentPhase(start, end, today);
        String phase = requested == null ? current : requested;
        // 되돌려도 신고일은 지우지 않지만(8-4), 완료가 아니면 신고한 것으로 계산하지 않는다.
        var reportTask = isForeigner ? TaskCode.RESIDENCE_CHANGE_REPORT : TaskCode.MOVE_IN_REPORT;
        var facts =
                facts(
                        contract,
                        roadAddress(contract),
                        isForeigner,
                        stored.get(reportTask) == TaskStatus.DONE);
        var codes = codes(phase);
        var tasks = new ArrayList<Task>();
        for (int i = 0; i < codes.size(); i++) {
            var code = codes.get(i);
            var task =
                    TaskDates.task(
                            code, i + 1, stored.getOrDefault(code, TaskStatus.TODO), facts, today);
            tasks.add(
                    new Task(
                            task.taskCode(),
                            task.order(),
                            task.status(),
                            task.isApplicable(),
                            task.dueDate(),
                            task.dDay(),
                            task.deadline(),
                            task.effectiveAt(),
                            registryIds.get(code)));
        }
        // 비대상 항목은 분모·다음 할 일에서 뺀다(사용자가 고른 SKIPPED와 구분).
        var applicable = tasks.stream().filter(Task::isApplicable).toList();
        int done = (int) applicable.stream().filter(t -> t.status() == TaskStatus.DONE).count();
        var next =
                applicable.stream()
                        .filter(t -> t.status() == TaskStatus.TODO)
                        .findFirst()
                        .map(t -> new Next(t.taskCode(), phase, t.dDay()))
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
                        .filter(e -> inPhase(phase, LocalDate.parse(e.date()), start, end))
                        .sorted(
                                Comparator.comparing(Item::date)
                                        .thenComparing(
                                                Item::time,
                                                Comparator.nullsFirst(Comparator.naturalOrder()))
                                        .thenComparing(Item::id))
                        .toList();
        return new TimelineResponse(
                today.toString(),
                current,
                phase,
                done,
                applicable.size(),
                next,
                List.copyOf(tasks),
                filtered,
                ManualScheduleService.boundary(start, today),
                ManualScheduleService.boundary(end, today));
    }

    static List<TaskCode> codes(String phase) {
        return switch (phase) {
            case "BEFORE" -> BEFORE;
            case "AFTER" -> AFTER;
            default -> DURING;
        };
    }

    /** BEFORE는 계약일(없으면 잔금일) 미만, DURING은 [계약일, 잔금일), AFTER는 잔금일 이상. */
    static boolean inPhase(String phase, LocalDate day, LocalDate start, LocalDate end) {
        return switch (phase) {
            // 상한이 잔금일을 넘지 않아야 BEFORE와 AFTER가 같은 일정을 함께 보이지 않는다.
            case "BEFORE" -> {
                LocalDate limit = start != null ? start : end;
                yield limit == null || day.isBefore(limit);
            }
            case "AFTER" -> end != null && !day.isBefore(end);
            default -> includes(day, start, end);
        };
    }

    static TaskDates.Facts facts(
            Contract c, String roadAddress, boolean foreigner, boolean reported) {
        if (c == null) return TaskDates.Facts.visitor(foreigner);
        return new TaskDates.Facts(
                c.getContractDate(),
                c.getBalanceDate(),
                c.getMoveInDate(),
                reported ? c.getMoveInReportDate() : null,
                c.getLeaseEndDate(),
                c.getDeposit(),
                c.getMonthlyRent(),
                c.getLeaseType(),
                roadAddress,
                foreigner);
    }

    // 임대차 신고 지역 판정에만 쓴다. 저장 형식이 깨졌으면 주소가 없는 것으로 보고 금액 기준만 쓴다.
    private String roadAddress(Contract c) {
        if (c == null || c.getAddress() == null) return null;
        try {
            var node = json.readTree(c.getAddress()).get("roadAddress");
            return node == null || !node.isString() ? null : node.asString();
        } catch (JacksonException e) {
            return null;
        }
    }

    static boolean includes(LocalDate day, LocalDate start, LocalDate end) {
        return (start == null || !day.isBefore(start)) && (end == null || day.isBefore(end));
    }

    static String currentPhase(LocalDate start, LocalDate end, LocalDate today) {
        if (start == null || today.isBefore(start)) return "BEFORE";
        return end != null && !today.isBefore(end) ? "AFTER" : "DURING";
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
