package kr.ansimzip.auth.google;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.concurrent.*;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.auth.service.AuthService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class GoogleAccountTest {
    @Autowired AuthService auth;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    final Set<Long> ids = new HashSet<>();

    @AfterEach
    void cleanup() {
        ids.forEach(users::deleteById);
    }

    @Test
    void 구글은_sub만으로_재사용하고_닉네임이_같은_카카오와_개발회원은_합치지_않는다() {
        String sub = UUID.randomUUID().toString();
        var g = auth.googleLogin(sub);
        ids.add(g.getId());
        var dev = auth.devLogin("안심집 사용자");
        ids.add(dev.getId());
        long kakao =
                4000000000L + Math.abs(UUID.randomUUID().getLeastSignificantBits() % 1000000000);
        var k = auth.kakaoLogin(kakao);
        ids.add(k.getId());
        assertEquals(3, ids.size());
        assertEquals(g.getId(), auth.googleLogin(sub).getId());
        assertEquals(sub, g.getGoogleSub());
        assertNull(dev.getGoogleSub());
        assertNull(k.getGoogleSub());
        assertNull(g.getKakaoId());
    }

    @Test
    void 동시에_처음_로그인해도_한_회원이고_기존_프로필은_덮지_않는다() throws Exception {
        String sub = UUID.randomUUID().toString();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var gate = new CountDownLatch(1);
            Callable<Long> work =
                    () -> {
                        gate.await();
                        return auth.googleLogin(sub).getId();
                    };
            var a = pool.submit(work);
            var b = pool.submit(work);
            gate.countDown();
            long id = a.get(10, TimeUnit.SECONDS);
            ids.add(id);
            assertEquals(id, b.get(10, TimeUnit.SECONDS));
            jdbc.update(
                    "update users set nickname='내 이름', is_foreigner=true, language='en' where id=?",
                    id);
            var again = auth.googleLogin(sub);
            assertEquals("내 이름", again.getNickname());
            assertTrue(again.isForeigner());
            assertEquals("en", again.getLanguage().code());
        }
    }
}
