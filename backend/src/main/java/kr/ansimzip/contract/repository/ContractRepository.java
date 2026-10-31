package kr.ansimzip.contract.repository;

import java.util.Optional;
import kr.ansimzip.contract.domain.Contract;
import org.springframework.data.jpa.repository.*;

public interface ContractRepository extends JpaRepository<Contract, Long> {
    Optional<Contract> findByUserId(long userId);

    // 계약이 아직 없는 첫 저장도 사용자 행으로 직렬화한다.
    @Query(value = "select id from users where id = :userId for update", nativeQuery = true)
    Optional<Long> lockUser(long userId);
}
