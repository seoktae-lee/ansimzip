/**
 * 카카오 로그인 버튼의 말풍선 심볼 (카카오 로그인 디자인 가이드: 버튼 왼쪽에 심볼을 둔다).
 * 색은 버튼 글자색(kakao-ink)을 그대로 쓴다. 크기는 ActionButton 이 svg 를 20px 로 맞춘다.
 */
export function KakaoSymbol() {
  return (
    <svg viewBox="0 0 18 18" aria-hidden focusable="false">
      <path
        fill="currentColor"
        d="M9 1.5C4.58 1.5 1 4.32 1 7.8c0 2.24 1.49 4.21 3.74 5.33l-.95 3.48c-.08.3.26.54.52.37l4.15-2.75c.18.01.36.02.54.02 4.42 0 8-2.82 8-6.3S13.42 1.5 9 1.5Z"
      />
    </svg>
  );
}
