package kr.ansimzip.timeline.repository;

import java.time.OffsetDateTime;
import java.util.List;
import kr.ansimzip.timeline.domain.TaskCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationDeliveryRepository {
    private final JdbcTemplate jdbc;

    public NotificationDeliveryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 이 슬롯을 내가 보내기로 잡는다. 이미 누가 잡았으면 false(중복 발송 방지의 유일한 기준). */
    public boolean claim(long userId, OffsetDateTime slotAt, List<TaskCode> codes) {
        return jdbc.update(
                        "insert into notification_delivery(user_id, slot_at, task_codes) values (?,?,?) on conflict do nothing",
                        userId,
                        slotAt,
                        codes.stream().map(Enum::name).toArray(String[]::new))
                == 1;
    }

    public void markSent(long userId, OffsetDateTime slotAt, OffsetDateTime now) {
        jdbc.update(
                "update notification_delivery set sent_at=? where user_id=? and slot_at=?",
                now,
                userId,
                slotAt);
    }

    /** 모든 구독에 일시 실패했을 때 2시간 창 안에서 다시 시도하도록 놓아준다. */
    public void release(long userId, OffsetDateTime slotAt) {
        jdbc.update(
                "delete from notification_delivery where user_id=? and slot_at=? and sent_at is null",
                userId,
                slotAt);
    }

    public int deleteBefore(OffsetDateTime cutoff) {
        return jdbc.update("delete from notification_delivery where slot_at < ?", cutoff);
    }
}
