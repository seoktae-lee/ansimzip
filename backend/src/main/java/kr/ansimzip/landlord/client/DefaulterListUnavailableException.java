package kr.ansimzip.landlord.client;

/** 명단을 받지 못했다. 응답이 200 이어도 쓰지 않는다. 메시지에 키·이름·주소를 넣지 않는다. */
public class DefaulterListUnavailableException extends RuntimeException {

    public DefaulterListUnavailableException(String message) {
        super(message);
    }
}
