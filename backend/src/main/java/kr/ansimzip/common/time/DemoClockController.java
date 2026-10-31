package kr.ansimzip.common.time;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** demo 프로필에서만 열린다. 운영 서버에서 날짜를 바꿀 수 있으면 안 된다. */
@RestController
@RequestMapping("/api/v1/demo")
@Profile("demo")
public class DemoClockController {

    private final DemoClock clock;

    public DemoClockController(DemoClock clock) {
        this.clock = clock;
    }

    @PutMapping("/clock")
    public DemoClockResponse setClock(@Valid @RequestBody DemoClockRequest request) {
        clock.setNow(request.now());
        return new DemoClockResponse(OffsetDateTime.now(clock));
    }

    public record DemoClockRequest(@NotNull OffsetDateTime now) {}

    public record DemoClockResponse(OffsetDateTime now) {}
}
