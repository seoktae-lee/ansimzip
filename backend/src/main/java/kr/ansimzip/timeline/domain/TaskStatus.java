package kr.ansimzip.timeline.domain;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum TaskStatus {
    TODO,
    DONE,
    SKIPPED;

    // 숫자를 enum 순서로 받아 완료 상태로 바꾸지 않도록 이름만 허용한다.
    @JsonCreator
    public static TaskStatus fromJson(String value) {
        return TaskStatus.valueOf(value);
    }
}
