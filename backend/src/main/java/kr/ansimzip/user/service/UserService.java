package kr.ansimzip.user.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import kr.ansimzip.auth.domain.Language;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.error.FieldErrorDto;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/** 내 정보 수정 · 탈퇴 (API.md 8-1 {@code PATCH /me} · {@code DELETE /me}). */
@Service
public class UserService {

    static final int NICKNAME_MAX = 20;

    private final UserRepository users;
    private final Clock clock;

    public UserService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    /**
     * 보낸 키만 바꾼다. 키를 보냈는데 값이 {@code null}이면 400 이다(빠진 키와 구별하려고 {@link JsonNode}로 받는다). 모르는 키는 무시한다.
     */
    @Transactional
    public User update(long userId, JsonNode body) {
        if (body == null || !body.isObject()) {
            throw ApiException.invalid("body", Reason.INVALID_FORMAT);
        }
        List<FieldErrorDto> errors = new ArrayList<>();
        String nickname = body.has("nickname") ? nickname(body.get("nickname"), errors) : null;
        Boolean isForeigner = body.has("isForeigner") ? bool(body, "isForeigner", errors) : null;
        Language language = body.has("language") ? language(body.get("language"), errors) : null;
        Boolean notificationEnabled =
                body.has("notificationEnabled") ? bool(body, "notificationEnabled", errors) : null;
        if (!errors.isEmpty()) {
            throw new ApiException(
                    ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.title(), errors);
        }

        User user = find(userId);
        user.updateProfile(
                nickname, isForeigner, language, notificationEnabled, OffsetDateTime.now(clock));
        return user;
    }

    /**
     * 회원 행을 지운다. 계약 · 일정 · 완료 상태 · 등기부 결과 · 알림 구독은 FK {@code on delete cascade}로 같이 지워진다. 세션 정리는 이
     * 트랜잭션이 커밋된 뒤 컨트롤러가 한다(구글로그인_API.md 3장 순서).
     */
    @Transactional
    public void delete(long userId) {
        users.delete(find(userId));
        users.flush();
    }

    /** 세션은 있는데 회원이 없으면(다른 탭에서 이미 탈퇴) 로그인 안 한 것으로 본다. {@code GET /me}와 같다 */
    private User find(long userId) {
        return users.findById(userId).orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED));
    }

    private static String nickname(JsonNode node, List<FieldErrorDto> errors) {
        if (node.isNull()) {
            errors.add(new FieldErrorDto("nickname", Reason.REQUIRED));
            return null;
        }
        if (!node.isString()) {
            errors.add(new FieldErrorDto("nickname", Reason.INVALID_FORMAT));
            return null;
        }
        String value = node.asString().strip();
        if (value.isEmpty()) {
            errors.add(new FieldErrorDto("nickname", Reason.REQUIRED));
            return null;
        }
        // 줄바꿈 같은 제어 문자는 화면 한 줄에 못 그린다
        if (value.codePoints().anyMatch(Character::isISOControl)) {
            errors.add(new FieldErrorDto("nickname", Reason.INVALID_FORMAT));
            return null;
        }
        // DB varchar(20)은 글자(코드 포인트) 수로 센다. 이모지 하나도 한 글자다
        if (value.codePointCount(0, value.length()) > NICKNAME_MAX) {
            errors.add(new FieldErrorDto("nickname", Reason.TOO_LONG));
            return null;
        }
        return value;
    }

    private static Boolean bool(JsonNode body, String key, List<FieldErrorDto> errors) {
        JsonNode node = body.get(key);
        if (node.isNull()) {
            errors.add(new FieldErrorDto(key, Reason.REQUIRED));
            return null;
        }
        if (!node.isBoolean()) {
            errors.add(new FieldErrorDto(key, Reason.INVALID_FORMAT));
            return null;
        }
        return node.booleanValue();
    }

    private static Language language(JsonNode node, List<FieldErrorDto> errors) {
        if (node.isNull()) {
            errors.add(new FieldErrorDto("language", Reason.REQUIRED));
            return null;
        }
        if (node.isString()) {
            for (Language l : Language.values()) {
                if (l.code().equals(node.asString())) return l;
            }
        }
        errors.add(new FieldErrorDto("language", Reason.INVALID_FORMAT));
        return null;
    }
}
