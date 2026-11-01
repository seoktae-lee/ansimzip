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
    // 같은 법 시행령 제4조의3: 둘 중 하나라도 "초과"면 신고 대상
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
            boolean foreigner) {
        static Facts visitor(boolean foreigner) {
            return new Facts(null, null, null, null, null, null, null, foreigner);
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
                effectiveAt(code, f, due),
                null);
    }

    static boolean applicable(TaskCode code, Facts f) {
        return switch (code) {
            case MOVE_IN_REPORT -> !f.foreigner();
            case RESIDENCE_CHANGE_REPORT -> f.foreigner();
            // 보증금을 모르면 대상인지 판단할 수 없으므로 숨기지 않는다.
            case LEASE_REPORT ->
                    f.deposit() == null
                            || f.deposit() > LEASE_REPORT_DEPOSIT
                            || (f.monthlyRent() != null && f.monthlyRent() > LEASE_REPORT_RENT);
            default -> true;
        };
    }

    static LocalDate dueDate(TaskCode code, Facts f) {
        return switch (code) {
            case MOVE_IN_REPORT, LEASE_REPORT, RESIDENCE_CHANGE_REPORT -> f.balanceDate();
            case REGISTRY_AFTER_MOVE_IN, DEPOSIT_GUARANTEE -> plus(reportBase(f), 1);
            default -> f.contractDate();
        };
    }

    static LocalDate deadline(TaskCode code, Facts f) {
        return switch (code) {
            case MOVE_IN_REPORT -> plus(entry(f), MOVE_IN_REPORT_DAYS);
            case RESIDENCE_CHANGE_REPORT -> plus(entry(f), RESIDENCE_CHANGE_DAYS);
            case LEASE_REPORT -> plus(f.contractDate(), LEASE_REPORT_DAYS);
            case DEPOSIT_GUARANTEE -> midpoint(f.contractDate(), f.leaseEndDate());
            default -> null;
        };
    }

    /** 대항력은 신고 당일이 아니라 다음 날 0시에 생긴다(주택임대차보호법 제3조 ①). */
    static String effectiveAt(TaskCode code, Facts f, LocalDate due) {
        LocalDate reported =
                switch (code) {
                    case MOVE_IN_REPORT ->
                            f.moveInReportDate() != null ? f.moveInReportDate() : due;
                    case RESIDENCE_CHANGE_REPORT -> due;
                    default -> null;
                };
        if (reported == null) return null;
        // 시각을 24시간 더하지 않고 날짜를 넘겨 0시를 잡아야 월말·윤일에도 정확하다.
        return reported.plusDays(1).atStartOfDay(ClockConfig.SEOUL).format(OFFSET);
    }

    private static LocalDate entry(Facts f) {
        return f.moveInDate() != null ? f.moveInDate() : f.balanceDate();
    }

    private static LocalDate reportBase(Facts f) {
        return f.moveInReportDate() != null ? f.moveInReportDate() : f.balanceDate();
    }

    private static LocalDate midpoint(LocalDate start, LocalDate end) {
        if (start == null || end == null) return null;
        return start.plusDays(ChronoUnit.DAYS.between(start, end) / 2);
    }

    private static LocalDate plus(LocalDate day, int days) {
        return day == null ? null : day.plusDays(days);
    }

    private static String string(LocalDate day) {
        return day == null ? null : day.toString();
    }
}
