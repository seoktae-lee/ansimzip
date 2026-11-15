package kr.ansimzip.timeline.service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import kr.ansimzip.common.time.ClockConfig;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.TimelineResponse.Task;

/** 법정기한_타임라인_API.md의 날짜 규칙. DB 없이 검증하도록 입력은 값만 받는다. */
public final class TaskDates {
    // 주민등록법 제16조 ①, 출입국관리법 제36조 ①, 부동산 거래신고법 제6조의2 ① (2026-11-02 원문 확인)
    static final int MOVE_IN_REPORT_DAYS = 14;
    static final int RESIDENCE_CHANGE_DAYS = 15;
    static final int LEASE_REPORT_DAYS = 30;
    // 같은 법 시행령 제4조의3 ①: 둘 중 하나라도 "초과"면 신고 대상
    static final long LEASE_REPORT_DEPOSIT = 60_000_000L;
    static final long LEASE_REPORT_RENT = 300_000L;
    // toString()은 0초를 생략하므로(…T00:00+09:00) 명세 예시 형식으로 고정한다.
    private static final DateTimeFormatter OFFSET =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    public record Facts(
            LocalDate contractDate,
            LocalDate balanceDate,
            LocalDate moveInDate,
            LocalDate moveInReportDate,
            LocalDate leaseEndDate,
            Long deposit,
            Long monthlyRent,
            String leaseType,
            String roadAddress,
            boolean foreigner) {
        static Facts visitor(boolean foreigner) {
            return new Facts(null, null, null, null, null, null, null, null, null, foreigner);
        }
    }

    private TaskDates() {}

    public static Task task(TaskCode code, int order, TaskStatus stored, Facts f, LocalDate today) {
        if (!applicable(code, f))
            return new Task(code, order, TaskStatus.SKIPPED, false, null, null, null, null, null);
        LocalDate due = dueDate(code, f);
        return new Task(
                code,
                order,
                stored,
                true,
                string(due),
                due == null ? null : ChronoUnit.DAYS.between(today, due),
                string(deadline(code, f)),
                effectiveAt(code, f),
                null);
    }

    static boolean applicable(TaskCode code, Facts f) {
        return switch (code) {
            case MOVE_IN_REPORT -> !f.foreigner();
            case RESIDENCE_CHANGE_REPORT -> f.foreigner();
            case LEASE_REPORT -> leaseAmountCovered(f) && leaseRegionCovered(f.roadAddress());
            default -> true;
        };
    }

    // 보증금을 모르면 대상인지 판단할 수 없으므로 숨기지 않는다(화면이 "대상인지 확인" 안내).
    private static boolean leaseAmountCovered(Facts f) {
        if (f.deposit() == null) return true;
        // 전세로 바꾸기 전에 저장된 월세가 남아 있어도 대상 판정에 쓰지 않는다.
        long rent = "JEONSE".equals(f.leaseType()) || f.monthlyRent() == null ? 0 : f.monthlyRent();
        return f.deposit() > LEASE_REPORT_DEPOSIT || rent > LEASE_REPORT_RENT;
    }

    // 시행령 제4조의3 ②: 군은 광역시·경기도 관할만 신고 대상이다. 문언대로 강원·전북특별자치도의 군도 제외한다.
    static boolean leaseRegionCovered(String roadAddress) {
        if (roadAddress == null) return true;
        String[] words = roadAddress.strip().split("\\s+");
        if (words.length < 2) return true;
        boolean metroOrGyeonggi = words[0].endsWith("광역시") || words[0].equals("경기도");
        return metroOrGyeonggi || !words[1].endsWith("군");
    }

    static LocalDate dueDate(TaskCode code, Facts f) {
        return switch (code) {
            case REGISTRY_BEFORE_BALANCE -> f.balanceDate();
            // 잔금 뒤에 입주하면 입주 전에 신고를 안내하지 않는다.
            case MOVE_IN_REPORT, RESIDENCE_CHANGE_REPORT -> entry(f);
            // 계약 후 단계지만 기한이 잔금보다 먼저 올 수 있어 빠른 날로 안내한다.
            case LEASE_REPORT -> earlier(f.balanceDate(), deadline(code, f));
            case REGISTRY_AFTER_MOVE_IN, DEPOSIT_GUARANTEE -> plus(reportBase(f), 1);
            default -> f.contractDate();
        };
    }

    static LocalDate deadline(TaskCode code, Facts f) {
        return switch (code) {
            case MOVE_IN_REPORT -> plus(entry(f), MOVE_IN_REPORT_DAYS);
            case RESIDENCE_CHANGE_REPORT -> plus(entry(f), RESIDENCE_CHANGE_DAYS);
            case LEASE_REPORT -> plus(f.contractDate(), LEASE_REPORT_DAYS);
            // HUG 안내의 "전세계약기간의 1/2"은 임대차가 시작되는 잔금일부터 잰다. 계약서 쓴 날은 기간의 시작이 아니고,
            // 신고가 늦어도 계약기간은 늘지 않으므로 신고일은 넣지 않는다.
            case DEPOSIT_GUARANTEE -> midpoint(f.balanceDate(), f.leaseEndDate());
            default -> null;
        };
    }

    /**
     * 대항력은 신고 당일이 아니라 다음 날 0시에 생긴다(주택임대차보호법 제3조 ①). 외국인은 체류지 변경신고가 전입신고를 갈음하므로(출입국관리법 제88조의2) 같은
     * 신고일을 쓴다. 실제 신고 전에는 예정일로 미리 계산하지 않는다.
     */
    static String effectiveAt(TaskCode code, Facts f) {
        if (code != TaskCode.MOVE_IN_REPORT && code != TaskCode.RESIDENCE_CHANGE_REPORT)
            return null;
        if (f.moveInReportDate() == null) return null;
        // 시각을 24시간 더하지 않고 날짜를 넘겨 0시를 잡아야 월말·윤일에도 정확하다.
        return f.moveInReportDate().plusDays(1).atStartOfDay(ClockConfig.SEOUL).format(OFFSET);
    }

    private static LocalDate entry(Facts f) {
        return f.moveInDate() != null ? f.moveInDate() : f.balanceDate();
    }

    private static LocalDate reportBase(Facts f) {
        return f.moveInReportDate() != null ? f.moveInReportDate() : entry(f);
    }

    // 시작일이 종료일 뒤로 간 뒤집힌 기간은 중간 날짜를 만들지 않는다.
    private static LocalDate midpoint(LocalDate start, LocalDate end) {
        if (start == null || end == null || !end.isAfter(start)) return null;
        return start.plusDays(ChronoUnit.DAYS.between(start, end) / 2);
    }

    private static LocalDate earlier(LocalDate a, LocalDate b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isBefore(b) ? a : b;
    }

    private static LocalDate plus(LocalDate day, int days) {
        return day == null ? null : day.plusDays(days);
    }

    private static String string(LocalDate day) {
        return day == null ? null : day.toString();
    }
}
