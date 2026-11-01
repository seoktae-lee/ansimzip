package kr.ansimzip.timeline.domain;

import jakarta.persistence.*;
import java.time.*;
import kr.ansimzip.timeline.dto.ManualScheduleRequest.Kind;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "timeline_event")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TimelineEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    @Column(length = 100)
    private String clientKey;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private Kind kind;

    @Column(length = 30)
    private String eventType;

    @Column(length = 20)
    private String source;

    @Column(length = 120)
    private String title;

    private LocalDate date;

    // 시각만 있는 TIME을 서버 기본 시간대에 따라 변환하지 않는다.
    @JdbcTypeCode(SqlTypes.LOCAL_TIME)
    private LocalTime time;

    private int sortOrder;

    public static TimelineEvent user(
            long userId,
            String key,
            Kind kind,
            String title,
            LocalDate date,
            LocalTime time,
            int order) {
        TimelineEvent value = new TimelineEvent();
        value.userId = userId;
        value.clientKey = key;
        value.kind = kind;
        value.title = title;
        value.date = date;
        value.time = time;
        value.sortOrder = order;
        value.source = "USER";
        value.eventType =
                switch (kind) {
                    case MOVE_IN, MOVE_IN_REPORT, INTERIM_PAYMENT -> kind.name();
                    default -> "OTHER";
                };
        return value;
    }

    public String clientIdentity() {
        return clientKey == null ? "server:" + id : clientKey;
    }

    public Kind editKind() {
        return kind == null ? Kind.CUSTOM : kind;
    }

    public void replaceFrom(TimelineEvent next) {
        kind = next.kind;
        eventType = next.eventType;
        title = next.title;
        date = next.date;
        time = next.time;
        sortOrder = next.sortOrder;
    }
}
