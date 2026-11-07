package kr.ansimzip.registry.repository;

import java.util.List;
import java.util.Optional;
import kr.ansimzip.registry.domain.RegistryCheck;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RegistryCheckRepository extends JpaRepository<RegistryCheck, Long> {

    Optional<RegistryCheck> findByIdAndUserId(long id, long userId);

    List<RegistryCheck> findByUserIdAndPurposeOrderByIdDesc(
            long userId, RegistryCheckPurpose purpose);

    /** 비교 기준: 이 결과보다 먼저 저장한 같은 사용자 · 같은 집(고유번호 해시)의 가장 최근 계약 전 결과 (8-7 {@code base}) */
    Optional<RegistryCheck> findFirstByUserIdAndPurposeAndPropertyKeyHashAndIdLessThanOrderByIdDesc(
            long userId, RegistryCheckPurpose purpose, String propertyKeyHash, long id);

    /** 집주인 이름 대조 기준: 소유자 이름을 읽은 가장 최근 결과 (8-7 owner-match). 목적은 가리지 않는다 */
    @Query(
            value =
                    "select * from registry_check where user_id = :userId"
                            + " and cardinality(owner_name_hashes) > 0 order by id desc limit 1",
            nativeQuery = true)
    Optional<RegistryCheck> findLatestWithOwnerNames(@Param("userId") long userId);
}
