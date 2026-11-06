package kr.ansimzip.registry.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import kr.ansimzip.registry.parser.MortgageItem;
import kr.ansimzip.registry.parser.RegistrySection;
import kr.ansimzip.registry.parser.RestrictionItem;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 저장한 등기부 확인 한 번 (API.md 6장 {@code registry_check}, V5). 원본 · 실명 · 주소는 없다. */
@Entity
@Table(name = "registry_check")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RegistryCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RegistryCheckPurpose purpose;

    private OffsetDateTime issuedAt;

    @Column(nullable = false)
    private boolean pendingApplication;

    @Column(nullable = false)
    private boolean hasTrust;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false)
    private List<String> ownerNameHashes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OwnerNameMatch ownerNameMatch;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private List<String> ownerTransferReceiptNos;

    @Column(nullable = false)
    private int mortgageCount;

    /** 금액을 못 읽은 근저당은 빠진 합계 (8-7) */
    @Column(nullable = false)
    private long maxClaimTotal;

    @Column(nullable = false)
    private boolean addressMatched;

    @Column(nullable = false)
    private boolean mortgageSourceMismatch;

    @Column(nullable = false)
    private boolean restrictionSourceMismatch;

    /** 부동산 고유번호 HMAC. 같은 집의 계약 전 결과만 비교 기준으로 쓴다. 못 읽었으면 null */
    @Column(length = 64)
    private String propertyKeyHash;

    @Column(nullable = false)
    private OffsetDateTime createdAt;

    // 한 번에 십수 건이라 결과를 읽을 때 늘 같이 쓴다
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "registry_check_id", nullable = false)
    @OrderBy("sortOrder")
    private List<RegistryEntry> entries = new ArrayList<>();

    public static RegistryCheck of(long userId, RegistrySnapshot s, OffsetDateTime now) {
        RegistryCheck c = new RegistryCheck();
        c.userId = userId;
        c.purpose = s.purpose();
        c.issuedAt = s.issuedAt();
        c.pendingApplication = s.pendingApplication();
        c.hasTrust = s.hasTrust();
        c.ownerNameHashes = List.copyOf(s.ownerNameHashes());
        c.ownerNameMatch = s.ownerNameMatch();
        c.ownerTransferReceiptNos =
                s.ownerTransferReceiptNos() == null
                        ? null
                        : List.copyOf(s.ownerTransferReceiptNos());
        c.mortgageCount = s.mortgages().size();
        c.maxClaimTotal =
                s.mortgages().stream()
                        .map(MortgageItem::maxClaimAmount)
                        .filter(Objects::nonNull)
                        .mapToLong(Long::longValue)
                        .sum();
        c.addressMatched = s.addressMatched();
        c.mortgageSourceMismatch = s.mortgageSourceMismatch();
        c.restrictionSourceMismatch = s.restrictionSourceMismatch();
        c.propertyKeyHash = s.propertyKeyHash();
        c.createdAt = now;
        int order = 0;
        for (MortgageItem m : s.mortgages()) {
            c.entries.add(
                    new RegistryEntry(
                            RegistryEntryKind.MORTGAGE,
                            RegistrySection.EUL,
                            m.rankNo(),
                            m.receiptDate(),
                            m.receiptNo(),
                            m.maxClaimAmount(),
                            order++));
        }
        for (RestrictionItem r : s.restrictions()) {
            c.entries.add(
                    new RegistryEntry(
                            RegistryEntryKind.of(r.type()),
                            r.section(),
                            r.rankNo(),
                            r.receiptDate(),
                            r.receiptNo(),
                            null,
                            order++));
        }
        return c;
    }

    /** 저장한 값을 카드 계산에 쓰는 모양으로 되돌린다 */
    public RegistrySnapshot toSnapshot() {
        List<MortgageItem> mortgages = new ArrayList<>();
        List<RestrictionItem> restrictions = new ArrayList<>();
        for (RegistryEntry e : entries) {
            if (e.getKind() == RegistryEntryKind.MORTGAGE) {
                mortgages.add(
                        new MortgageItem(
                                e.getRankNo(),
                                e.getReceiptDate(),
                                e.getReceiptNo(),
                                e.getMaxClaimAmount()));
            } else {
                restrictions.add(
                        new RestrictionItem(
                                e.getKind().restrictionType(),
                                e.getSection(),
                                e.getRankNo(),
                                e.getReceiptDate(),
                                e.getReceiptNo()));
            }
        }
        return new RegistrySnapshot(
                purpose,
                issuedAt,
                pendingApplication,
                hasTrust,
                ownerNameHashes == null ? List.of() : List.copyOf(ownerNameHashes),
                ownerNameMatch,
                ownerTransferReceiptNos == null ? null : List.copyOf(ownerTransferReceiptNos),
                addressMatched,
                mortgageSourceMismatch,
                restrictionSourceMismatch,
                List.copyOf(mortgages),
                List.copyOf(restrictions),
                propertyKeyHash);
    }
}
