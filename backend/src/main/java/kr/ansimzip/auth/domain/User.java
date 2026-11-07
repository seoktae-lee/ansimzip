package kr.ansimzip.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 사용자. 실명은 받지 않는다 — 닉네임만 (API.md 0장). */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 카카오 회원번호. dev-login 사용자는 null */
    private Long kakaoId;

    @Column(length = 255)
    private String googleSub;

    @Column(nullable = false, length = 20)
    private String nickname;

    @Column(nullable = false)
    private boolean isForeigner;

    @Column(nullable = false, length = 2)
    private Language language;

    @Column(nullable = false)
    private boolean notificationEnabled;

    private OffsetDateTime onboardedAt;

    @Column(nullable = false)
    private OffsetDateTime createdAt;

    @Column(nullable = false)
    private OffsetDateTime updatedAt;

    private User(Long kakaoId, String nickname, OffsetDateTime now) {
        this.kakaoId = kakaoId;
        this.nickname = nickname;
        this.isForeigner = false;
        this.language = Language.KO;
        this.notificationEnabled = true;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** local 프로필 dev-login 전용 사용자 */
    public static User dev(String nickname, OffsetDateTime now) {
        return new User(null, nickname, now);
    }
}
