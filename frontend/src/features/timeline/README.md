# 계약 중 타임라인 — 첫 화면

석태 담당 UI PDF의 **1 · 7 · 7-1**을 구현한 첫 단위다. 기존 AppHeader·PhaseToggle·BottomTabBar와 디자인 토큰을 사용한다.

- `/timeline`: 날짜 미정, 고정 할 일 5개, 일정관리 안내.
- 계약 전·중·후 토글은 로고 줄 아래에 고정하고, 진행률 카드와 일정은 함께 스크롤한다. 미리보기에도 같은 배치를 적용한다.
- 개발 서버의 `/timeline/preview?state=progress`: 일부 완료. `empty`, `complete`, `skipped`로 다른 상태를 확인한다. 예시 데이터는 개발 빌드에만 포함되며 저장하지 않는다.
- 계약 전·후, 할 일 상세, 일정관리는 기존 Placeholder로 연결된다. 실제 조회·완료 저장·일정 편집은 다음 단위다.

`DuringTimeline`은 `DuringTimelineData`를 받아 그린다. API 연결 시 계약일·잔금일 및 서버의 D-Day 값을 전달한다. 브라우저에서 D-Day를 다시 계산하지 않는다. `SKIPPED`는 완료 수에 포함하지 않고, 적용 대상인 할 일을 모두 `DONE`으로 확인했을 때 완료 안내를 표시한다.

검증 명령(frontend 폴더, Node 22 이상):

```sh
node --experimental-strip-types --test tests/*.test.mjs
npm run lint
npm run build
```

진행 상태·해당 없음·건너뛰기·동일 날짜의 여러 일정·한국 시간대 날짜 표시를 테스트한다. 모바일 브라우저 360px·390px에서 네 상태의 가로 넘침과 이동을 확인했다. 실기기 확인과 API 로딩·오류 처리는 후속 작업이다.
