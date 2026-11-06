package kr.ansimzip.landlord.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class HugDefaulterListClientTest {

    private static final String SECRET = "키+/=값";

    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private String serve(int status, String body, long delayMillis) throws IOException {
        return serve(status, body, delayMillis, new AtomicReference<>());
    }

    private String serve(int status, String body, long delayMillis, AtomicReference<String> query)
            throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/",
                exchange -> {
                    query.set(exchange.getRequestURI().getRawQuery());
                    try {
                        Thread.sleep(delayMillis);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "text/html");
                    exchange.sendResponseHeaders(status, bytes.length);
                    exchange.getResponseBody().write(bytes);
                    exchange.close();
                });
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/list";
    }

    private static HugDefaulterListClient client(String url) {
        return new HugDefaulterListClient(SECRET, url, Duration.ofSeconds(5));
    }

    @Test
    void 키를_API_KEY로_인코딩해_보내고_행을_읽는다() throws IOException {
        AtomicReference<String> query = new AtomicReference<>();
        String url =
                serve(
                        200,
                        "[{\"STDD_DT\":\"20260228\",\"CUST_NM\":\"홍길동\",\"AGE\":\"54\",\"ADDR\":\"서울\"}]",
                        0,
                        query);

        List<DefaulterListClient.Row> rows = client(url).fetchAll();

        assertThat(rows)
                .containsExactly(new DefaulterListClient.Row("20260228", "홍길동", "54", "서울"));
        assertThat(java.net.URLDecoder.decode(query.get(), StandardCharsets.UTF_8))
                .isEqualTo("API_KEY=" + SECRET);
        // 인코딩하지 않은 + 는 서버에서 공백으로 읽혀 키가 틀어진다
        assertThat(query.get()).doesNotContain("+");
    }

    @Test
    void HTTP_200의_ERROR_CODE는_실패다() {
        assertUnavailable("[{\"ERROR_CODE\":\"31\",\"ERROR_MSG\":\"EXPIRED API_KEY.\"}]");
    }

    @Test
    void 빈_명단은_없음이_아니라_실패다() {
        assertUnavailable("[]");
    }

    @Test
    void JSON이_아니면_실패다() {
        assertUnavailable("<html>점검 중</html>");
    }

    @Test
    void 배열이_아니면_실패다() {
        assertUnavailable("{\"CUST_NM\":\"홍길동\"}");
    }

    @Test
    void 이름이_없는_행이_있으면_실패다() {
        assertUnavailable("[{\"STDD_DT\":\"20260228\",\"CUST_NM\":\" \",\"AGE\":\"54\"}]");
    }

    @Test
    void HTTP_오류는_실패이고_메시지에_키가_없다() throws IOException {
        String url = serve(500, "서버 오류", 0);

        assertThatThrownBy(() -> client(url).fetchAll())
                .isInstanceOf(DefaulterListUnavailableException.class)
                .hasNoCause()
                .message()
                .doesNotContain(SECRET);
    }

    @Test
    void 시간을_넘기면_실패이고_메시지에_키가_없다() throws IOException {
        String url = serve(200, "[]", 2_000);
        HugDefaulterListClient client =
                new HugDefaulterListClient(SECRET, url, Duration.ofMillis(300));

        assertThatThrownBy(client::fetchAll)
                .isInstanceOf(DefaulterListUnavailableException.class)
                .hasNoCause()
                .message()
                .doesNotContain(SECRET);
    }

    private static void assertUnavailable(String body) {
        assertThatThrownBy(
                        () -> HugDefaulterListClient.parse(body.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(DefaulterListUnavailableException.class);
    }
}
