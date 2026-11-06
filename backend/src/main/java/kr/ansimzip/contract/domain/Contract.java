package kr.ansimzip.contract.domain;

import jakarta.persistence.*;
import java.time.*;
import java.util.Objects;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "contract")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Contract {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long userId;

    private String houseType;
    private String leaseType;

    // 8-3의 주소 6개 키를 JSON 문자열 그대로 둔다(서버가 다시 조회하지 않음).
    @JdbcTypeCode(SqlTypes.JSON)
    private String address;

    private LocalDate contractDate;
    private LocalDate downPaymentDate;
    private LocalDate interimPaymentDate;

    // 시각만 있는 TIME을 서버 기본 시간대에 따라 변환하지 않는다.
    @JdbcTypeCode(SqlTypes.LOCAL_TIME)
    private LocalTime downPaymentTime;

    private LocalDate balanceDate;
    private LocalDate brokerFeeDate;
    private LocalDate registryCheckDate;
    private LocalDate leaseEndDate;
    private LocalDate moveInReportDate;
    // 법정 기한 계산에 쓰고 PATCH /contracts/current 로만 바꾼다.
    private LocalDate moveInDate;
    private Long deposit;
    private Long monthlyRent;
    private long revision;
    private OffsetDateTime updatedAt;

    public static Contract forUser(long userId) {
        Contract value = new Contract();
        value.userId = userId;
        return value;
    }

    /** 8-3 판정: 계약일 전 BEFORE, 계약일~잔금일 전 DURING, 잔금일부터 AFTER, 날짜 없으면 BEFORE. */
    public static String phaseOf(LocalDate start, LocalDate end, LocalDate today) {
        if (start == null || today.isBefore(start)) return "BEFORE";
        return end != null && !today.isBefore(end) ? "AFTER" : "DURING";
    }

    /**
     * 값이 하나라도 바뀌었을 때만 저장 시각을 바꾼다(같은 값 재전송은 재시도로 본다). revision은 수동 일정 스냅샷의 키만 지키므로 올리지 않고, 새 행일 때만
     * V3 제약(revision >= 1)에 맞춰 1로 만든다.
     */
    public boolean applyDetails(
            String houseType,
            String leaseType,
            Long deposit,
            Long monthlyRent,
            String address,
            LocalDate moveInDate,
            LocalDate leaseEndDate,
            OffsetDateTime now) {
        boolean changed =
                !Objects.equals(this.houseType, houseType)
                        || !Objects.equals(this.leaseType, leaseType)
                        || !Objects.equals(this.deposit, deposit)
                        || !Objects.equals(this.monthlyRent, monthlyRent)
                        || !Objects.equals(this.address, address)
                        || !Objects.equals(this.moveInDate, moveInDate)
                        || !Objects.equals(this.leaseEndDate, leaseEndDate);
        if (!changed) return false;
        this.houseType = houseType;
        this.leaseType = leaseType;
        this.deposit = deposit;
        this.monthlyRent = monthlyRent;
        this.address = address;
        this.moveInDate = moveInDate;
        this.leaseEndDate = leaseEndDate;
        updatedAt = now;
        if (revision == 0) revision = 1;
        return true;
    }

    public void recordMoveInReport(LocalDate day, OffsetDateTime now) {
        moveInReportDate = day;
        updatedAt = now;
        revision++;
    }

    public void replaceDates(
            LocalDate down,
            LocalTime time,
            LocalDate balance,
            LocalDate fee,
            LocalDate registry,
            OffsetDateTime now) {
        contractDate = down;
        downPaymentDate = down;
        downPaymentTime = time;
        balanceDate = balance;
        brokerFeeDate = fee;
        registryCheckDate = registry;
        updatedAt = now;
        revision++;
    }
}
