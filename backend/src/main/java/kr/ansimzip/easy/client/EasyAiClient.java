package kr.ansimzip.easy.client;

/**
 * 쉬운 말 전용 AI 호출. 일정 추출 · 특약 대조가 쓰는 {@code common/ai} 의 GPT 와 따로 둔다(쉬운 말만 Gemini, 2026-11-13 결정).
 *
 * <p>구현은 {@code user} 를 {@code Masker} 로 가린 뒤 보낸다. 실패하면 {@code ApiException(LLM_FAILED)}, 20초 넘으면
 * {@code ApiException(EXTERNAL_API_TIMEOUT)}, 공급자 한도가 다 찼으면 {@link QuotaExhaustedException}.
 */
public interface EasyAiClient {

    /**
     * @param system 서비스가 정한 지시문(사용자 글 아님 → 마스킹 안 함)
     * @param user 사용자가 쓴 글
     */
    String complete(String system, String user);

    /** Gemini 가 429(무료 한도 초과 등)를 돌려줬다. 그날은 더 부르지 않는다. */
    class QuotaExhaustedException extends RuntimeException {
        public QuotaExhaustedException() {
            super("AI 공급자 한도 초과", null, false, false);
        }
    }
}
