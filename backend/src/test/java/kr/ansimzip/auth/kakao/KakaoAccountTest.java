package kr.ansimzip.auth.kakao;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.concurrent.*;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.auth.service.AuthService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class KakaoAccountTest {
    @Autowired AuthService auth;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    final List<Long> ids = new ArrayList<>();

    long providerId() {
        return -Math.abs(UUID.randomUUID().getLeastSignificantBits() % 1000000000L) + 2000000000L;
    }

    @AfterEach
    void cleanup() {
        ids.forEach(users::deleteById);
    }

    @Test
    void 재로그인은_동일회원이고_개발회원과_자동병합하지않음() {
        User dev = auth.devLogin("안심집 사용자");
        ids.add(dev.getId());
        long k = providerId();
        User a = auth.kakaoLogin(k);
        ids.add(a.getId());
        User b = auth.kakaoLogin(k);
        assertEquals(a.getId(), b.getId());
        assertNotEquals(dev.getId(), a.getId());
        assertEquals(k, a.getKakaoId());
        assertEquals("안심집 사용자", a.getNickname());
    }

    @Test
    void 동시에처음로그인해도_중복회원없이_기존프로필보존() throws Exception {
        long k = providerId();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var gate = new CountDownLatch(1);
            Callable<Long> work =
                    () -> {
                        gate.await();
                        return auth.kakaoLogin(k).getId();
                    };
            var a = pool.submit(work);
            var b = pool.submit(work);
            gate.countDown();
            long id = a.get(10, TimeUnit.SECONDS);
            ids.add(id);
            assertEquals(id, b.get(10, TimeUnit.SECONDS));
            jdbc.update(
                    "update users set nickname='내 닉네임', is_foreigner=true, language='en' where id=?",
                    id);
            User again = auth.kakaoLogin(k);
            assertEquals("내 닉네임", again.getNickname());
            assertTrue(again.isForeigner());
            assertEquals("en", again.getLanguage().code());
        }
    }
}
