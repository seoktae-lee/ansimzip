package kr.ansimzip.registry.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.contract.domain.Contract;
import kr.ansimzip.contract.repository.ContractRepository;
import kr.ansimzip.registry.domain.OwnerNameMatch;
import kr.ansimzip.registry.domain.RegistryCheck;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import kr.ansimzip.registry.domain.RegistrySnapshot;
import kr.ansimzip.registry.dto.OwnerMatchResponse;
import kr.ansimzip.registry.dto.RegistryCheckResponse;
import kr.ansimzip.registry.repository.RegistryCheckRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인 사용자의 등기부 결과 저장 · 조회 (API.md 8-7, 6장 V5).
 *
 * <p>비교 기준(base)과 계약일은 읽을 때마다 다시 찾는다. 계약일을 나중에 고쳐도 결과 화면이 지금 계약에 맞게 보인다.
 */
@Service
public class RegistryCheckStore {

    private final RegistryCheckRepository checks;
    private final ContractRepository contracts;
    private final Clock clock;
    private final OwnerNameHasher hasher;

    public RegistryCheckStore(
            RegistryCheckRepository checks,
            ContractRepository contracts,
            Clock clock,
            OwnerNameHasher hasher) {
        this.checks = checks;
        this.contracts = contracts;
        this.clock = clock;
        this.hasher = hasher;
    }

    @Transactional
    public long save(long userId, RegistrySnapshot snapshot) {
        return checks.save(RegistryCheck.of(userId, snapshot, OffsetDateTime.now(clock))).getId();
    }

    /** 남의 결과도 없는 결과처럼 404 로 돌려준다(있는지조차 알리지 않는다). */
    @Transactional(readOnly = true)
    public RegistryCheckResponse get(long userId, long id) {
        RegistryCheck check =
                checks.findByIdAndUserId(id, userId)
                        .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        return respond(check, contractDate(userId));
    }

    @Transactional(readOnly = true)
    public List<RegistryCheckResponse> list(long userId, RegistryCheckPurpose purpose) {
        LocalDate contractDate = contractDate(userId);
        return checks.findByUserIdAndPurposeOrderByIdDesc(userId, purpose).stream()
                .map(check -> respond(check, contractDate))
                .toList();
    }

    /**
     * 계약 중 1번 집주인 본인 확인 (8-7 owner-match). 등기부를 다시 올리지 않고, 저장해 둔 가장 최근 결과의 소유자 이름 해시와 비교한다. 공동 소유면
     * 한 명이라도 같으면 {@code MATCHED}. 이름은 해시로만 비교하고 남기지 않는다.
     *
     * <p>소유자 이름을 못 읽은 결과는 비교할 수 없어 건너뛴다. 그런 결과만 있으면 {@code NO_REGISTRY} 로 보고 등기부를 다시 올리게 한다.
     */
    @Transactional(readOnly = true)
    public OwnerMatchResponse ownerMatch(long userId, String name) {
        return checks.findLatestWithOwnerNames(userId)
                .map(
                        check ->
                                new OwnerMatchResponse(
                                        check.getOwnerNameHashes().contains(hasher.hash(name))
                                                ? OwnerNameMatch.MATCHED
                                                : OwnerNameMatch.NOT_MATCHED,
                                        check.getId(),
                                        check.getIssuedAt()))
                .orElseGet(() -> new OwnerMatchResponse(OwnerNameMatch.NO_REGISTRY, null, null));
    }

    /** 잔금 전 · 전입 다음 날 주소 칸이 비면 저장된 내 계약 주소로 대조한다(8-7). 계약이 없으면 null. */
    @Transactional(readOnly = true)
    public String contractAddress(long userId) {
        return contracts.findByUserId(userId).map(Contract::getAddress).orElse(null);
    }

    /**
     * 비교 기준은 같은 집(고유번호 해시가 같은) 계약 전 결과만 쓴다. 여러 집을 조회했거나 다른 집 등기부를 올렸을 때 엉뚱한 집과 비교해 기존 근저당을 "새
     * 근저당"으로 띄우지 않으려고. 고유번호를 못 읽었으면 같은 집인지 알 수 없어 기준 없이 계약 전 규칙을 쓴다.
     */
    private RegistryCheckResponse respond(RegistryCheck check, LocalDate contractDate) {
        RegistryJudge.Saved base =
                check.getPurpose() == RegistryCheckPurpose.BEFORE_CONTRACT
                                || check.getPropertyKeyHash() == null
                        ? null
                        : checks.findFirstByUserIdAndPurposeAndPropertyKeyHashAndIdLessThanOrderByIdDesc(
                                        check.getUserId(),
                                        RegistryCheckPurpose.BEFORE_CONTRACT,
                                        check.getPropertyKeyHash(),
                                        check.getId())
                                .map(RegistryCheckStore::saved)
                                .orElse(null);
        return RegistryJudge.respond(check.toSnapshot(), saved(check), base, contractDate);
    }

    private LocalDate contractDate(long userId) {
        return contracts.findByUserId(userId).map(Contract::getContractDate).orElse(null);
    }

    private static RegistryJudge.Saved saved(RegistryCheck check) {
        return new RegistryJudge.Saved(check.getId(), check.getCreatedAt(), check.toSnapshot());
    }
}
