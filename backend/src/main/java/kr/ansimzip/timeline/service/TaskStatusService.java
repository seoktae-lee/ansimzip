package kr.ansimzip.timeline.service;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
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
    private final Clock clock;

    public TaskStatusService(
            ContractRepository contracts, TaskStatusRepository statuses, Clock clock) {
        this.contracts = contracts;
        this.statuses = statuses;
        this.clock = clock;
    }

    @Transactional
    public TaskStatusResponse put(long userId, TaskCode code, TaskStatusRequest input) {
        if (input.status() == null) throw ApiException.invalid("status", Reason.REQUIRED);
        if (input.doneDate() != null
                && (code != TaskCode.MOVE_IN_REPORT || input.status() != TaskStatus.DONE))
            throw ApiException.invalid("doneDate", Reason.INVALID_FORMAT);
        LocalDate day = ManualScheduleService.date(input.doneDate(), "doneDate");
        // 수동 일정 저장과 같은 사용자 행을 잠가 신고일·revision·상태를 함께 반영한다.
        contracts.lockUser(userId).orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED));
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
}
