package kr.ansimzip.auth.repository;

import java.util.Optional;
import kr.ansimzip.auth.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findFirstByKakaoIdIsNullAndNicknameOrderByIdAsc(String nickname);
}
