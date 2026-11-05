package kr.ansimzip.registry.repository;

import java.util.List;
import java.util.Optional;
import kr.ansimzip.registry.domain.RegistryCheck;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistryCheckRepository extends JpaRepository<RegistryCheck, Long> {

    Optional<RegistryCheck> findByIdAndUserId(long id, long userId);

    List<RegistryCheck> findByUserIdAndPurposeOrderByIdDesc(
            long userId, RegistryCheckPurpose purpose);

    /** 비교 기준: 이 결과보다 먼저 저장한 같은 사용자의 가장 최근 계약 전 결과 (8-7 {@code base}) */
    Optional<RegistryCheck> findFirstByUserIdAndPurposeAndIdLessThanOrderByIdDesc(
            long userId, RegistryCheckPurpose purpose, long id);
}
