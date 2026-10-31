package kr.ansimzip.timeline.repository;

import java.util.List;
import kr.ansimzip.timeline.domain.TimelineEvent;
import org.springframework.data.jpa.repository.*;

public interface TimelineEventRepository extends JpaRepository<TimelineEvent, Long> {
    List<TimelineEvent> findByUserIdAndSourceOrderBySortOrderAscIdAsc(long userId, String source);

    @Modifying
    @Query("delete from TimelineEvent e where e.userId = :userId and e.source = 'USER'")
    void deleteUserEvents(long userId);
}
