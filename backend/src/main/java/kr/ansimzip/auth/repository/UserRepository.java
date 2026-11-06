package kr.ansimzip.auth.repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import kr.ansimzip.auth.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByKakaoId(Long kakaoId);

    @Modifying
    @Query(
            value =
                    "insert into users (kakao_id, nickname, created_at, updated_at) values (:kakaoId, '안심집 사용자', :now, :now) on conflict (kakao_id) do nothing",
            nativeQuery = true)
    void createKakaoIfAbsent(@Param("kakaoId") long kakaoId, @Param("now") OffsetDateTime now);

    Optional<User> findFirstByKakaoIdIsNullAndNicknameOrderByIdAsc(String nickname);
}
