package kr.ansimzip.common.ai;

/**
 * LLM 요청 한 건.
 *
 * @param system 서비스가 정한 지시문(사용자 글 아님 → 마스킹 안 함)
 * @param user 사용자 글이 섞인 본문. {@link LlmClient} 구현이 보내기 직전에 반드시 마스킹한다
 * @param maxTokens 출력 상한
 */
public record LlmPrompt(String system, String user, long maxTokens) {

    public static LlmPrompt of(String system, String user) {
        return new LlmPrompt(system, user, 4096);
    }
}
