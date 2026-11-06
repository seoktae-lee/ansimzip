package kr.ansimzip.timeline.repository;

import java.util.Collection;
import java.util.List;
import kr.ansimzip.timeline.domain.TimelineEvent;
import org.springframework.data.jpa.repository.*;

public interface TimelineEventRepository extends JpaRepository<TimelineEvent, Long> {
    List<TimelineEvent> findByUserIdOrderByDateAscIdAsc(long userId);

    List<TimelineEvent> findByUserIdAndSourceOrderBySortOrderAscIdAsc(long userId, String source);

    List<TimelineEvent> findByUserIdAndClientKeyIn(long userId, Collection<String> clientKeys);
}
