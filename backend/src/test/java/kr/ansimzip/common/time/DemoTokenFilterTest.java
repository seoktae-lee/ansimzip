package kr.ansimzip.common.time;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;

class DemoTokenFilterTest {
    MockHttpServletResponse call(String token, String path, String header) throws Exception {
        var request = new MockHttpServletRequest("POST", path);
        if (header != null) request.addHeader(DemoTokenFilter.HEADER, header);
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();
        new DemoTokenFilter(token).doFilter(request, response, chain);
        if (chain.getRequest() != null) response.setStatus(200);
        return response;
    }

    @Test
    void demoPathsNeedExactTokenAndClosedWhenTokenIsBlank() throws Exception {
        String clock = "/api/v1/demo/clock", notify = "/api/v1/demo/notify-now";
        assertEquals(200, call("s3cret-token", clock, "s3cret-token").getStatus());
        assertEquals(200, call("s3cret-token", notify, "s3cret-token").getStatus());
        // 없거나 틀리면 경로가 있다는 것도 알리지 않는다.
        assertEquals(404, call("s3cret-token", clock, null).getStatus());
        assertEquals(404, call("s3cret-token", clock, "s3cret-tokeN").getStatus());
        assertEquals(404, call("s3cret-token", clock, "s3cret").getStatus());
        var closed = call("", notify, "");
        assertEquals(404, closed.getStatus());
        assertTrue(closed.getContentType().startsWith("application/problem+json"));
        assertEquals(404, call("  ", notify, "  ").getStatus());
        // 다른 경로는 건드리지 않는다.
        assertEquals(200, call("", "/api/v1/timeline", null).getStatus());
    }
}
