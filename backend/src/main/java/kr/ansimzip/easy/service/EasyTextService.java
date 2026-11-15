package kr.ansimzip.easy.service;

import java.util.Set;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.easy.client.EasyAiClient;
import kr.ansimzip.easy.dto.EasyTextMode;
import kr.ansimzip.easy.dto.EasyTextResponse;
import org.springframework.stereotype.Service;

/** API.md 8-10. 입력 · 결과를 저장하지 않는다(로그에도 남기지 않는다). */
@Service
public class EasyTextService {

    /** 결과 글자 수 상한 (API.md 8-10). 지시문은 한국어 200자 · 다른 언어 300자로 쓰게 하고, 넘치면 여기서 자른다 */
    static final int MAX_RESULT = 600;

    /** 입력 글자 수 상한 (API.md 8-10) */
    public static final int MAX_TEXT = 200;

    /** 해석 결과 언어로 받을 수 있는 값 */
    public static final Set<String> LANGUAGES = EasyTextPrompts.LANGUAGES.keySet();

    private final EasyAiClient client;
    private final EasyTextQuota quota;

    public EasyTextService(EasyAiClient client, EasyTextQuota quota) {
        this.client = client;
        this.quota = quota;
    }

    public EasyTextResponse convert(long userId, EasyTextMode mode, String text, String language) {
        EasyTextQuota.Use use = quota.take(userId);
        String result;
        try {
            result = client.complete(EasyTextPrompts.system(mode, language), text);
        } catch (EasyAiClient.QuotaExhaustedException e) {
            quota.exhaustToday(use);
            throw new ApiException(ErrorCode.AI_QUOTA_EXCEEDED);
        } catch (RuntimeException e) {
            quota.refund(use);
            throw e;
        }
        return new EasyTextResponse(mode, cut(result), use.remaining());
    }

    static String cut(String text) {
        String s = text.strip();
        if (s.codePointCount(0, s.length()) <= MAX_RESULT) return s;
        return s.substring(0, s.offsetByCodePoints(0, MAX_RESULT - 1)) + "…";
    }
}
