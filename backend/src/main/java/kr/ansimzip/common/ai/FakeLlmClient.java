package kr.ansimzip.common.ai;

import kr.ansimzip.common.privacy.Masker;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code ANTHROPIC_API_KEY} 가 없을 때 쓰는 가짜. 화면 흐름만 확인할 수 있게 한다.
 *
 * <p>{@link #completeJson} 은 빈 객체 {@code {}} 를 그 타입으로 읽어 돌려준다(필드는 전부 null). 도메인 단위 테스트는 이 클래스 대신 각자
 * 목(mock)을 쓰는 게 낫다.
 */
public class FakeLlmClient implements LlmClient {

    private final JsonMapper jsonMapper;

    public FakeLlmClient(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public String complete(LlmPrompt prompt) {
        String masked = Masker.mask(prompt.user());
        String head = masked.length() > 50 ? masked.substring(0, 50) + "…" : masked;
        return "[가짜 AI 응답] " + head;
    }

    @Override
    public <T> T completeJson(LlmPrompt prompt, Class<T> type) {
        return jsonMapper.readValue("{}", type);
    }
}
