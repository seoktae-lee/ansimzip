# 안심집 (AnsimZip)

> 곁에 물어볼 사람 없이 첫 임대차 계약을 하는 사람의 보증금을,
> 계약서를 쓰는 순간부터 입주까지 지킨다.

2026 AI·디지털 기반 사회문제 해결 챌린지 · 서비스 개발 부문

---

## 기술 스택

| 영역 | 사용 |
|---|---|
| 백엔드 | Java 21 · Spring Boot 4.1.1 · Spring Data JPA · Flyway |
| 프론트 | React · TypeScript · Vite · Tailwind + shadcn/ui |
| 데이터 | PostgreSQL 16 · Redis 7 |
| 인프라 | Docker Compose · nginx · GitHub Actions |

---

## 처음 시작하기

### 1. 사전 준비 (각자 한 번만)

세 가지만 설치하면 됩니다.

| | 무엇 | 어디서 |
|---|---|---|
| 1 | **Java 21** (Temurin) — 버전 꼭 21 | https://adoptium.net |
| 2 | **Node.js LTS** | https://nodejs.org |
| 3 | **Docker Desktop** | https://www.docker.com |

> **PostgreSQL · Redis · Gradle 은 설치하지 마세요.** Docker와 프로젝트가 알아서 처리합니다.
> 직접 설치하면 포트가 겹쳐서 원인 찾기 어려운 문제가 생깁니다.

확인:

```bash
java -version    # 21.0.x 로 시작해야 함
node -v          # v22 이상
docker --version
```

### 2. 클론

```bash
git clone https://github.com/seoktae-lee/ansimzip.git
cd ansimzip
```

### 3. DB 실행

Docker Desktop을 켠 상태에서:

```bash
docker compose -f infra/docker-compose.yml up -d
```

### 4. 백엔드 실행

```bash
cd backend
./gradlew bootRun      # 윈도우는  .\gradlew bootRun
```

### 5. 확인

```bash
curl http://localhost:8080/api/v1/health
```

이렇게 나오면 성공입니다.

```json
{
  "status": "UP",
  "time": "2026-09-09T...+09:00",
  "database": "connected",
  "migration": "applied"
}
```

---

## 자주 쓰는 명령

```bash
# DB 켜기 / 끄기
docker compose -f infra/docker-compose.yml up -d
docker compose -f infra/docker-compose.yml down

# DB 완전 초기화 (데이터까지 삭제)
docker compose -f infra/docker-compose.yml down -v

# 백엔드 실행 / 테스트
cd backend && ./gradlew bootRun
cd backend && ./gradlew test
```

---

## 폴더 구조

```
ansimzip/
├─ backend/     Spring Boot (Java 21)
│  └─ src/main/java/kr/ansimzip/
│     ├─ auth/          로그인 · 토큰
│     ├─ contract/      계약 정보
│     ├─ clause/        특약 생성
│     ├─ timeline/      일정 · 알림
│     ├─ registry/      등기부 파싱
│     └─ common/        공통
├─ frontend/    React + Vite
├─ infra/       docker-compose · nginx · 배포 스크립트
└─ docs/        설계 문서
```

**도메인 패키지는 담당자별로 나눠져 있습니다.** 서로 다른 폴더를 만지면 Git 충돌이 거의 나지 않습니다.

---

## 협업 규칙

### 브랜치

`main`에 직접 push하지 않습니다. 항상 브랜치를 파서 PR로 합칩니다.

```bash
git switch main && git pull          # 1. 최신 상태로
git switch -c feat/특약추천           # 2. 브랜치 파기
# ... 작업 ...
git add . && git commit -m "feat: 특약 템플릿 룰 매칭 추가"
git push -u origin feat/특약추천      # 3. 올리고 GitHub에서 PR 생성
```

리뷰어 1명이 승인하면 머지됩니다.

### 커밋 메시지

```
feat:     기능 추가
fix:      버그 수정
refactor: 리팩터링
docs:     문서
chore:    설정 · 빌드
```

### 지켜야 할 것

- **작업 시작 전 항상 `git pull`.** 충돌 크기는 main에서 떨어져 있던 시간에 비례합니다
- **PR은 작게, 자주.** 기능 하나 끝날 때마다 올립니다
- **DB 마이그레이션 파일은 한 번 머지되면 수정 금지.** 항상 새 번호(`V2__`, `V3__`)로 추가합니다
- `build.gradle.kts` · `package.json`을 건드릴 땐 단톡방에 한마디. 여기가 충돌 단골입니다

---

## 주의

- `.env` 는 절대 커밋하지 않습니다. API 키가 들어갑니다
- `ddl-auto` 는 `validate` 로 고정입니다. `update` 로 바꾸면 스키마가 사람마다 갈라집니다
