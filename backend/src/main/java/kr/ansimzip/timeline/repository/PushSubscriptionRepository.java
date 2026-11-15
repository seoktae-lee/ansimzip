package kr.ansimzip.timeline.repository;

import java.time.OffsetDateTime;
import java.util.List;
import kr.ansimzip.common.push.PushSender.Target;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PushSubscriptionRepository {
    static final int MAX_PER_USER = 5;
    private final JdbcTemplate jdbc;

    public PushSubscriptionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 발송에 쓰는 구독 한 줄. id는 발송 기록이 기기별로 남는 기준이다. */
    public record Subscription(long id, Target target) {}

    /**
     * 같은 endpoint면 키를 갱신하고 지금 사용자로 옮긴다(한 기기에서 계정을 바꾼 경우). 5개를 넘으면 오래된 것부터 지운다. 옮겨 갔으면 그 구독 id를
     * 돌려준다(이전 사용자의 보내지 않은 기록을 지우게).
     */
    public Long upsert(long userId, Target target, OffsetDateTime now) {
        var previousOwner =
                jdbc.query(
                        "select id, user_id from push_subscription where endpoint=? for update",
                        (rs, i) -> new long[] {rs.getLong("id"), rs.getLong("user_id")},
                        target.endpoint());
        jdbc.update(
                """
                insert into push_subscription(user_id, endpoint, p256dh, auth, created_at, updated_at)
                values (?,?,?,?,?,?)
                on conflict (endpoint) do update set user_id=excluded.user_id, p256dh=excluded.p256dh,
                    auth=excluded.auth, updated_at=excluded.updated_at
                """,
                userId,
                target.endpoint(),
                target.p256dh(),
                target.auth(),
                now,
                now);
        jdbc.update(
                """
                delete from push_subscription where user_id=? and id not in (
                    select id from push_subscription where user_id=? order by updated_at desc, id desc limit ?)
                """,
                userId,
                userId,
                MAX_PER_USER);
        if (!previousOwner.isEmpty() && previousOwner.getFirst()[1] != userId)
            return previousOwner.getFirst()[0];
        return null;
    }

    public void delete(long userId, String endpoint) {
        jdbc.update(
                "delete from push_subscription where user_id=? and endpoint=?", userId, endpoint);
    }

    public List<Subscription> findByUser(long userId) {
        return jdbc.query(
                "select id, endpoint, p256dh, auth from push_subscription where user_id=? order by id",
                (rs, i) ->
                        new Subscription(
                                rs.getLong("id"),
                                new Target(
                                        rs.getString("endpoint"),
                                        rs.getString("p256dh"),
                                        rs.getString("auth"))),
                userId);
    }

    /** 404·410을 준 구독. 발송 기록은 cascade로 함께 지워진다. */
    public void deleteById(long id) {
        jdbc.update("delete from push_subscription where id=?", id);
    }

    /** 알림을 켠 사용자 중 구독이 있는 사람만. */
    public List<Long> usersToNotify() {
        return jdbc.queryForList(
                """
                select distinct s.user_id from push_subscription s join users u on u.id = s.user_id
                where u.notification_enabled order by s.user_id
                """,
                Long.class);
    }
}
