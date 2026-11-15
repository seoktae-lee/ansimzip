// 밖으로 나가는 링크는 이 파일 하나에 모은다 (API.md 10장). 주소가 바뀌면 여기만 고친다.
// 화면 문구(이름·설명)는 i18n 의 link.<key>.title / .desc

export const EXTERNAL_LINKS = {
  /** 행정안전부 주민등록증 진위확인 안내가 연결하는 정부24 */
  identityGov24: "https://plus.gov.kr/",
  /** 경찰청 교통민원24 — 운전면허증 진위여부 */
  efine: "https://www.efine.go.kr/main/main.do",
  /** 부동산거래관리시스템 — 주택 임대차 신고 */
  rtms: "https://rtms.molit.go.kr/",
  /** 주택도시보증공사 — 전세보증금 반환보증 */
  khug: "https://www.khug.or.kr/",
  /** 하이코리아 — 외국인 체류지 변경신고 */
  hikorea: "https://www.hikorea.go.kr/",
  /** 정부24 — 전입신고, 건축물대장(위반건축물) */
  gov24: "https://www.gov.kr/",
  /** 홈택스 — 국세 체납 확인 */
  hometax: "https://www.hometax.go.kr/",
  /** 위택스 — 지방세 체납 확인 */
  wetax: "https://www.wetax.go.kr/",
  /** 대법원 인터넷등기소 — 등기부 열람 */
  iros: "https://www.iros.go.kr/",
  /** 브이월드 — 부동산중개업 조회 */
  vworld: "https://www.vworld.kr/",
  /** 국토교통부 부동산공시가격알리미 — 공동주택가격 직접 찾기 */
  realtyprice: "https://www.realtyprice.kr/",
} as const;

export type ExternalLinkKey = keyof typeof EXTERNAL_LINKS;

/**
 * 전월세 전환율 화면에서 주변 전세 · 월세 시세를 직접 비교해 볼 곳.
 * LinkCard(link.<key> 문구)를 쓰지 않는 작은 글자 링크라 EXTERNAL_LINKS 와 나눈다. 화면 이름은 rentConversion.links
 */
export const MARKET_LINKS = {
  naverLand: "https://fin.land.naver.com/",
  zigbang: "https://www.zigbang.com/",
  dabang: "https://www.dabangapp.com/",
} as const;
