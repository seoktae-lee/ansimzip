package kr.ansimzip.registry.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import kr.ansimzip.registry.parser.RegistrySection;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 근저당 · 압류 등 한 건 (API.md 6장 {@code registry_entry}). 권리자 이름은 저장하지 않는다. */
@Entity
@Table(name = "registry_entry")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RegistryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RegistryEntryKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private RegistrySection section;

    private String rankNo;
    private LocalDate receiptDate;
    private String receiptNo;

    /** 근저당만. 못 읽으면 null */
    private Long maxClaimAmount;

    /** 화면에 보여 주던 순서(요약 우선 합집합)를 다시 읽을 때도 지킨다 */
    @Column(nullable = false)
    private int sortOrder;

    RegistryEntry(
            RegistryEntryKind kind,
            RegistrySection section,
            String rankNo,
            LocalDate receiptDate,
            String receiptNo,
            Long maxClaimAmount,
            int sortOrder) {
        this.kind = kind;
        this.section = section;
        this.rankNo = rankNo;
        this.receiptDate = receiptDate;
        this.receiptNo = receiptNo;
        this.maxClaimAmount = maxClaimAmount;
        this.sortOrder = sortOrder;
    }
}
