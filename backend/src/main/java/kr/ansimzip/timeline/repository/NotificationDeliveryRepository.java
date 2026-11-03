package kr.ansimzip.timeline.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import kr.ansimzip.timeline.domain.TaskCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 기기(구독) × 슬롯 × 할 일 발송 기록 (알림_API.md "기록 단위와 상태"). 시각 인자 중 real 은 실제 시각, slotAt 은 업무 시계 기준 슬롯이다. 외부
 * 전송 전후로 한 문장씩 자동 커밋해 트랜잭션 안에서 네트워크를 기다리지 않는다.
 */
@Repository
public class NotificationDeliveryRepository {
    private final JdbcTemplate jdbc;

    public NotificationDeliveryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 없는 행만 PENDING으로 넣는다. 이미 보냈거나 그만둔 행은 그대로라 같은 할 일을 다시 보내지 않는다. */
    public void addPending(
            long subscriptionId,
            long userId,
            OffsetDateTime slotAt,
            List<TaskCode> codes,
            Instant real) {
        var at = utc(real);
        for (var code : codes)
            jdbc.update(
                    """
                    insert into notification_delivery(subscription_id, user_id, slot_at, task_code, status,
                        next_attempt_at, created_at)
                    values (?,?,?,?,'PENDING',?,?) on conflict do nothing
                    """,
                    subscriptionId,
                    userId,
                    slotAt,
                    code.name(),
                    at,
                    at);
    }

    /**
     * 보낼 때가 된 PENDING 행에 lease를 걸어 가져간다. 한 문장이라 두 작업이 동시에 돌아도 한쪽만 가져간다. 기록 전에 서버가 멈추면 lease가 지난 뒤
     * 다시 가져간다.
     */
    public List<TaskCode> claim(
            long subscriptionId, OffsetDateTime slotAt, Instant real, Instant leaseUntil) {
        return jdbc
                .queryForList(
                        """
                        update notification_delivery set lease_until=?, attempts=attempts+1
                        where subscription_id=? and slot_at=? and status='PENDING' and next_attempt_at<=?
                          and (lease_until is null or lease_until<=?)
                        returning task_code
                        """,
                        String.class,
                        utc(leaseUntil),
                        subscriptionId,
                        slotAt,
                        utc(real),
                        utc(real))
                .stream()
                .map(TaskCode::valueOf)
                .toList();
    }

    /** 가져갔지만 이제 대상이 아닌 할 일(완료했거나 날짜가 바뀜)은 기록을 지운다. */
    public void drop(long subscriptionId, OffsetDateTime slotAt, List<TaskCode> codes) {
        for (var code : codes)
            jdbc.update(
                    "delete from notification_delivery where subscription_id=? and slot_at=? and task_code=? and status='PENDING'",
                    subscriptionId,
                    slotAt,
                    code.name());
    }

    public void markSent(
            long subscriptionId,
            OffsetDateTime slotAt,
            List<TaskCode> codes,
            int status,
            Instant real) {
        finish(subscriptionId, slotAt, codes, "SENT", status, utc(real));
    }

    public void markFailed(
            long subscriptionId, OffsetDateTime slotAt, List<TaskCode> codes, int status) {
        finish(subscriptionId, slotAt, codes, "FAILED", status, null);
    }

    /** 일시 실패. lease를 풀고 다음 시도 시각을 정한다. */
    public void retryAt(
            long subscriptionId,
            OffsetDateTime slotAt,
            List<TaskCode> codes,
            int status,
            Instant next) {
        for (var code : codes)
            jdbc.update(
                    """
                    update notification_delivery set lease_until=null, next_attempt_at=?, last_http_status=?
                    where subscription_id=? and slot_at=? and task_code=?
                    """,
                    utc(next),
                    status,
                    subscriptionId,
                    slotAt,
                    code.name());
    }

    /** 이번까지 시도한 횟수(가져갈 때 1씩 올린다). 백오프 간격을 정한다. */
    public int attempts(long subscriptionId, OffsetDateTime slotAt, List<TaskCode> codes) {
        Integer value =
                jdbc.queryForObject(
                        "select max(attempts) from notification_delivery where subscription_id=? and slot_at=? and task_code = any(?)",
                        Integer.class,
                        subscriptionId,
                        slotAt,
                        codes.stream().map(Enum::name).toArray(String[]::new));
        return value == null ? 1 : value;
    }

    /** 같은 기기가 다른 계정으로 옮겨 가면 이전 사용자의 할 일 이름이 뜨지 않게 보내지 않은 기록을 지운다. */
    public void dropPendingOf(long subscriptionId) {
        jdbc.update(
                "delete from notification_delivery where subscription_id=? and status='PENDING'",
                subscriptionId);
    }

    /** 실제 시각 기준으로 지운다. 시연 시계를 먼 미래로 옮겨도 중복 방지 기록이 사라지지 않는다. */
    public int deleteCreatedBefore(Instant real) {
        return jdbc.update("delete from notification_delivery where created_at < ?", utc(real));
    }

    private void finish(
            long subscriptionId,
            OffsetDateTime slotAt,
            List<TaskCode> codes,
            String status,
            int http,
            OffsetDateTime sentAt) {
        for (var code : codes)
            jdbc.update(
                    """
                    update notification_delivery set status=?, lease_until=null, last_http_status=?, sent_at=?
                    where subscription_id=? and slot_at=? and task_code=?
                    """,
                    status,
                    http,
                    sentAt,
                    subscriptionId,
                    slotAt,
                    code.name());
    }

    private static OffsetDateTime utc(Instant value) {
        return value.atOffset(ZoneOffset.UTC);
    }
}
