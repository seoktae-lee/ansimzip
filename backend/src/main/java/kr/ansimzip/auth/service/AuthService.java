package kr.ansimzip.auth.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final Clock clock;

    public AuthService(UserRepository userRepository, Clock clock) {
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /** 카카오 회원번호로만 연결한다. 같은 닉네임의 개발 계정과 자동 병합하지 않는다. */
    @Transactional
    public User kakaoLogin(long kakaoId) {
        if (kakaoId <= 0) throw new IllegalArgumentException("Invalid Kakao identity");
        userRepository.createKakaoIfAbsent(kakaoId, OffsetDateTime.now(clock));
        return userRepository.findByKakaoId(kakaoId).orElseThrow();
    }

    /** 같은 닉네임으로 다시 들어오면 같은 사용자. 개발 중 데이터가 이어지게 하려는 것 */
    @Transactional
    public User devLogin(String nickname) {
        return userRepository
                .findFirstByKakaoIdIsNullAndGoogleSubIsNullAndNicknameOrderByIdAsc(nickname)
                .orElseGet(
                        () -> userRepository.save(User.dev(nickname, OffsetDateTime.now(clock))));
    }

    /** 이메일·이름이나 다른 로그인 수단으로 기존 계정을 자동 연결하지 않는다. */
    @Transactional
    public User googleLogin(String sub) {
        if (sub == null || sub.isBlank() || sub.length() > 255)
            throw new IllegalArgumentException("Invalid Google identity");
        userRepository.createGoogleIfAbsent(sub, OffsetDateTime.now(clock));
        return userRepository.findByGoogleSub(sub).orElseThrow();
    }

    /** 세션은 있는데 사용자가 지워졌으면(탈퇴 직후 다른 탭 등) 로그인 안 한 것으로 본다 */
    @Transactional(readOnly = true)
    public User me(long userId) {
        return userRepository
                .findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_REQUIRED));
    }
}
