package kr.ansimzip.common.ai;

/**
 * 쉬운 말 · 카톡 일정 추출 · 특약 대조가 쓰는 LLM 호출. 구현은 {@link ClaudeLlmClient}, 키가 없으면 {@link FakeLlmClient}.
 *
 * <p>모든 구현은 {@link LlmPrompt#user()} 를 {@code Masker} 로 가린 뒤 보낸다. 호출하는 쪽이 따로 마스킹하지 않아도 된다.
 *
 * <p>실패하면 {@code ApiException(LLM_FAILED)}, 20초 넘으면 {@code ApiException(EXTERNAL_API_TIMEOUT)}. job
 * 안에서 부르면 {@code JobService} 가 job 유형의 실패 코드(EXTRACTION_FAILED 등)로 바꿔 준다.
 */
public interface LlmClient {

    /** 글로 답을 받는다 (쉬운 말). */
    String complete(LlmPrompt prompt);

    /**
     * JSON 스키마를 강제해서 받는다 (카톡 일정 추출 · 특약 대조). 스키마는 {@code type}(record)에서 만든다. 스키마 밖 값을 지어내는 일이 없게
     * 하려는 것 (API.md 8-5).
     */
    <T> T completeJson(LlmPrompt prompt, Class<T> type);
}
