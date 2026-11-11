package kr.ansimzip.timeline.service;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import kr.ansimzip.common.time.ClockConfig;
import kr.ansimzip.contract.domain.Contract;
import kr.ansimzip.contract.repository.ContractRepository;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.repository.TaskStatusRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskStatusService {
    private final ContractRepository contracts;
    private final TaskStatusRepository statuses;
    private final UserRepository users;
    private final Clock clock;

    public TaskStatusService(
            ContractRepository contracts,
            TaskStatusRepository statuses,
            UserRepository users,
            Clock clock) {
        this.contracts = contracts;
        this.statuses = statuses;
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    public TaskStatusResponse put(long userId, TaskCode code, TaskStatusRequest input) {
        if (input.status() == null) throw ApiException.invalid("status", Reason.REQUIRED);
        if (input.doneDate() != null && (!reportsMoveIn(code) || input.status() != TaskStatus.DONE))
            throw ApiException.invalid("doneDate", Reason.INVALID_FORMAT);
        LocalDate day = ManualScheduleService.date(input.doneDate(), "doneDate");
        // 신고는 이미 한 일이다. 미래 날짜를 받으면 신고 전인 사람에게 효력 시각이 보인다.
        if (day != null && day.isAfter(LocalDate.now(clock.withZone(ClockConfig.SEOUL))))
            throw ApiException.invalid("doneDate", Reason.OUT_OF_RANGE);
        // 수동 일정 저장과 같은 사용자 행을 잠가 신고일·revision·상태를 함께 반영한다.
        contracts.lockUser(userId).orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED));
        // 두 신고는 같은 칸에 저장하므로 비대상 쪽 신고일이 대상 쪽 날짜를 덮지 않게 막는다.
        if (day != null) {
            boolean foreigner =
                    users.findById(userId)
                            .orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED))
                            .isForeigner();
            if (foreigner != (code == TaskCode.RESIDENCE_CHANGE_REPORT))
                throw ApiException.invalid("doneDate", Reason.INVALID_FORMAT);
        }
        OffsetDateTime now =
                OffsetDateTime.now(clock.withZone(ClockConfig.SEOUL))
                        .truncatedTo(ChronoUnit.MICROS);
        boolean dateChanged = false;
        if (day != null) {
            Contract contract =
                    contracts.findByUserId(userId).orElseGet(() -> Contract.forUser(userId));
            if (!Objects.equals(contract.getMoveInReportDate(), day)) {
                contract.recordMoveInReport(day, now);
                contracts.saveAndFlush(contract);
                dateChanged = true;
            }
        }
        var previous = statuses.find(userId, code);
        if (!dateChanged && previous.isPresent() && previous.get().status() == input.status())
            return previous.get();
        var response = new TaskStatusResponse(code, input.status(), now);
        statuses.save(userId, response);
        return response;
    }

    /**
     * 로그인 직후 브라우저 완료 상태를 합친다(API.md 8-4). 같은 항목은 updatedAt이 늦은 쪽이 이기고, 같으면 서버 값을 둔다. 브라우저 시계가 앞서
     * 있으면 이후 서버 저장을 계속 이기므로 지금보다 늦은 시각은 지금으로 자른다. 알 수 없는 코드·상태·시각은 건너뛴다.
     */
    @Transactional
    public int sync(long userId, TaskSyncRequest input) {
        contracts.lockUser(userId).orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED));
        OffsetDateTime now =
                OffsetDateTime.now(clock.withZone(ClockConfig.SEOUL))
                        .truncatedTo(ChronoUnit.MICROS);
        Map<TaskCode, TaskStatusResponse> latest = new EnumMap<>(TaskCode.class);
        for (var item : input.statuses()) {
            var value = parse(item, now);
            if (value == null) continue;
            latest.merge(
                    value.taskCode(),
                    value,
                    (a, b) -> b.updatedAt().isAfter(a.updatedAt()) ? b : a);
        }
        Map<TaskCode, TaskStatusResponse> stored = new EnumMap<>(TaskCode.class);
        for (var value : statuses.findAll(userId)) stored.put(value.taskCode(), value);
        int saved = 0;
        for (var value : latest.values()) {
            var previous = stored.get(value.taskCode());
            if (previous != null && !value.updatedAt().isAfter(previous.updatedAt())) continue;
            statuses.save(userId, value);
            saved++;
        }
        return saved;
    }

    private static TaskStatusResponse parse(TaskSyncRequest.Item item, OffsetDateTime now) {
        if (item == null || item.taskCode() == null || item.status() == null) return null;
        try {
            var code = TaskCode.valueOf(item.taskCode());
            var status = TaskStatus.valueOf(item.status());
            var at = OffsetDateTime.parse(item.updatedAt()).truncatedTo(ChronoUnit.MICROS);
            return new TaskStatusResponse(code, status, at.isAfter(now) ? now : at);
        } catch (IllegalArgumentException | NullPointerException | DateTimeException e) {
            return null;
        }
    }

    // 외국인의 체류지 변경신고는 전입신고를 갈음해(출입국관리법 제88조의2) 같은 신고일 칸을 쓴다.
    private static boolean reportsMoveIn(TaskCode code) {
        return code == TaskCode.MOVE_IN_REPORT || code == TaskCode.RESIDENCE_CHANGE_REPORT;
    }
}
