package kr.ansimzip.price.client;

/** 실거래 API 를 못 쓴 경우. 화면에는 502 EXTERNAL_API_FAILED 로 나간다. */
public class TradeUnavailableException extends RuntimeException {

    public TradeUnavailableException(String message) {
        super(message);
    }
}
