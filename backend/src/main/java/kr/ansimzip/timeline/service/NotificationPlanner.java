package kr.ansimzip.timeline.service;

import java.time.*;
import java.util.*;
import kr.ansimzip.common.time.ClockConfig;
import kr.ansimzip.timeline.domain.TaskCode;

/** 알림_API.md의 슬롯·묶음·문구 규칙. 저장 없이 그때의 할 일로만 계산한다. */
public final class NotificationPlanner {
    static final Duration WINDOW = Duration.ofHours(2);
    static final LocalTime EVE = LocalTime.of(20, 0);
    static final LocalTime DAY = LocalTime.of(8, 0);
    private static final List<String> PHASES = List.of("BEFORE", "DURING", "AFTER");
    // 화면 i18n task.<code>.title 과 같은 문구. 개인정보는 넣지 않는다.
    static final Map<TaskCode, String> NAMES =
            Map.ofEntries(
                    Map.entry(TaskCode.REGISTRY_BEFORE_CONTRACT, "등기부 올려서 주소·빚 확인"),
                    Map.entry(TaskCode.DEPOSIT_RATIO, "보증금이 공시가격의 몇 %인지"),
                    Map.entry(TaskCode.RENT_CONVERSION, "전월세 전환율 확인"),
                    Map.entry(TaskCode.DEFAULTER_LIST, "집주인 이름 공개 명단 조회"),
                    Map.entry(TaskCode.LANDLORD_TAX, "집주인 밀린 세금 확인"),
                    Map.entry(TaskCode.LANDLORD_IDENTITY, "집주인 본인 확인"),
                    Map.entry(TaskCode.PROXY_CHECK, "대리인 위임 확인"),
                    Map.entry(TaskCode.AGENT_LICENSE, "중개사 등록·영업 확인"),
                    Map.entry(TaskCode.CONTRACT_LEDGER_MATCH, "계약서·건축물대장 대조"),
                    Map.entry(TaskCode.STANDARD_CLAUSE, "표준 특약 대조"),
                    Map.entry(TaskCode.REGISTRY_BEFORE_BALANCE, "잔금 전 등기부 확인"),
                    Map.entry(TaskCode.MOVE_IN_REPORT, "잔금 송금 후 전입신고"),
                    Map.entry(TaskCode.LEASE_REPORT, "주택 임대차 신고"),
                    Map.entry(TaskCode.REGISTRY_AFTER_MOVE_IN, "전입 다음 날 등기부 확인"),
                    Map.entry(TaskCode.DEPOSIT_GUARANTEE, "반환보증 가입"),
                    Map.entry(TaskCode.RESIDENCE_CHANGE_REPORT, "체류지 변경신고"));

    /** 알림 대상이 되는 할 일 하나(적용 대상 · TODO · 날짜 있음). */
    public record Due(TaskCode code, String phase, int order, LocalDate dueDate) {}

    /** 지금 창 안에 있는 슬롯 하나와 그 슬롯의 할 일(단계 → order 순). */
    public record Slot(OffsetDateTime slotAt, List<Due> tasks) {
        public Instant windowEnd() {
            return slotAt.toInstant().plus(WINDOW);
        }

        public List<TaskCode> codes() {
            return tasks.stream().map(Due::code).toList();
        }
    }

    public record Message(String title, String body, String url) {}

    private NotificationPlanner() {}

    public static List<Slot> plan(List<Due> tasks, Instant now) {
        var groups = new TreeMap<OffsetDateTime, List<Due>>();
        for (var task : tasks)
            for (var slot :
                    List.of(task.dueDate().minusDays(1).atTime(EVE), task.dueDate().atTime(DAY))) {
                var at = slot.atZone(ClockConfig.SEOUL).toOffsetDateTime();
                // 슬롯 시각(포함)부터 2시간(제외) 안에서만. 서버가 오래 멈췄으면 지난 알림은 건너뛴다.
                if (!now.isBefore(at.toInstant()) && now.isBefore(at.toInstant().plus(WINDOW)))
                    groups.computeIfAbsent(at, k -> new ArrayList<>()).add(task);
            }
        var out = new ArrayList<Slot>();
        groups.forEach((at, due) -> out.add(new Slot(at, sorted(due))));
        return out;
    }

    /**
     * 한 기기에 보낼 묶음의 문구. 대표 할 일은 단계(BEFORE → DURING → AFTER) 다음 order 순으로 가장 앞의 것이다. 실제로 할 순서와 같고,
     * 계약일에는 계약 전·중 할 일이 같은 날짜라 섞여 묶인다.
     */
    public static Message message(OffsetDateTime slotAt, List<Due> tasks) {
        var due = sorted(tasks);
        boolean eve = slotAt.atZoneSameInstant(ClockConfig.SEOUL).toLocalTime().equals(EVE);
        var first = due.getFirst();
        String body =
                NAMES.get(first.code()) + (due.size() > 1 ? " 외 " + (due.size() - 1) + "개" : "");
        if (due.stream()
                .anyMatch(
                        d ->
                                d.code() == TaskCode.MOVE_IN_REPORT
                                        || d.code() == TaskCode.RESIDENCE_CHANGE_REPORT))
            body += " · 효력은 신고 다음 날 0시부터";
        return new Message(
                (eve ? "내일" : "오늘") + " 할 일 " + due.size() + "개",
                body,
                "/timeline?phase=" + first.phase());
    }

    private static List<Due> sorted(List<Due> tasks) {
        var due = new ArrayList<>(tasks);
        due.sort(
                Comparator.comparing((Due d) -> PHASES.indexOf(d.phase()))
                        .thenComparing(Due::order));
        return due;
    }
}
