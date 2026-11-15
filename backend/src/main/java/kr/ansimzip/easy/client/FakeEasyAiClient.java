package kr.ansimzip.easy.client;

import kr.ansimzip.common.privacy.Masker;

/** 키 없이 로컬에서 화면을 만들 때만 쓴다. {@code prod} 에서는 고르지 않는다({@link EasyAiClientConfig}). */
public class FakeEasyAiClient implements EasyAiClient {

    @Override
    public String complete(String system, String user) {
        String masked = Masker.mask(user);
        String head = masked.length() > 40 ? masked.substring(0, 40) + "…" : masked;
        return "[연습용 답이에요. GEMINI_API_KEY 를 넣으면 진짜 답이 나와요] " + head;
    }
}
