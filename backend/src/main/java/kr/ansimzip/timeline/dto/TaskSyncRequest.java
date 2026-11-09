package kr.ansimzip.timeline.dto;

import jakarta.validation.constraints.*;
import java.util.List;

/**
 * POST /tasks/sync 본문(API.md 8-4). 브라우저에 쌓인 값이라 항목은 문자열로 받아 서비스에서 하나씩 거른다. 오래된 화면이 남긴 코드 하나 때문에 동기화
 * 전체가 막히면 브라우저 값을 영영 지울 수 없기 때문이다.
 */
public record TaskSyncRequest(@NotNull @Size(max = 100) List<Item> statuses) {
    public record Item(String taskCode, String status, String updatedAt) {}
}
