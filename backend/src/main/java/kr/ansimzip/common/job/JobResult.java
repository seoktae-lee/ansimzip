package kr.ansimzip.common.job;

/**
 * 작업 결과. 둘 중 하나만 쓴다 (API.md 2-4).
 *
 * <ul>
 *   <li>{@link #saved(long)} — DB 에 저장한 결과. 프론트는 {@code resultId} 로 다시 조회한다 (로그인 등기부)
 *   <li>{@link #body(Object)} — 저장하지 않는 결과. job 응답의 {@code result} 로 그대로 나간다 (카톡 추출 후보, 특약 대조, 비로그인
 *       등기부)
 * </ul>
 */
public record JobResult(Long resultId, Object body) {

    public static JobResult saved(long resultId) {
        return new JobResult(resultId, null);
    }

    public static JobResult body(Object body) {
        return new JobResult(null, body);
    }
}
