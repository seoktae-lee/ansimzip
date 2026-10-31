package kr.ansimzip.auth.dto;

import java.time.OffsetDateTime;
import kr.ansimzip.auth.domain.Language;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.common.time.ClockConfig;

/** {@code GET /me} (API.md 8-1). {@code PATCH /me}(동규)도 같은 본문을 돌려준다. */
public record MeResponse(
        Long id,
        String nickname,
        boolean isForeigner,
        Language language,
        boolean notificationEnabled,
        OffsetDateTime onboardedAt,
        OffsetDateTime createdAt) {

    public static MeResponse from(User user) {
        return new MeResponse(
                user.getId(),
                user.getNickname(),
                user.isForeigner(),
                user.getLanguage(),
                user.isNotificationEnabled(),
                seoul(user.getOnboardedAt()),
                seoul(user.getCreatedAt()));
    }

    /** DB 에서 읽은 시각은 드라이버에 따라 +00:00 으로 올 수 있어 +09:00 으로 맞춘다 (API.md 2-1). */
    private static OffsetDateTime seoul(OffsetDateTime time) {
        return time == null ? null : time.atZoneSameInstant(ClockConfig.SEOUL).toOffsetDateTime();
    }
}
