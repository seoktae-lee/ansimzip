package kr.ansimzip.contract.domain;

import jakarta.persistence.*;
import java.time.*;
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

    // 시각만 있는 TIME을 서버 기본 시간대에 따라 변환하지 않는다.
    @JdbcTypeCode(SqlTypes.LOCAL_TIME)
    private LocalTime downPaymentTime;

    private LocalDate balanceDate;
    private LocalDate brokerFeeDate;
    private LocalDate registryCheckDate;
    private LocalDate leaseEndDate;
    private LocalDate moveInReportDate;
    // 타임라인 법정 기한 계산용 읽기 값. 입력 경로(PATCH /contracts/current)는 후속.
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
