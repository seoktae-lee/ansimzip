/** 알려진 내장 브라우저에서는 구글 OAuth 대신 외부 브라우저 안내를 보여 준다. */
export function isEmbeddedBrowser(userAgent: string) {
  return /KAKAOTALK|Instagram|FBAN|FBAV|NAVER|DaumApps|Line\/|;\s*wv\)/i.test(userAgent);
}

export function loginReturnPath(location: { pathname: string; search: string }) {
  const query = new URLSearchParams(location.search);
  query.delete("loginError");
  return location.pathname + (query.size ? `?${query}` : "");
}

export function loginFailureNotice(code: string | null) {
  return code === "KAKAO_FAILED" ? "failed" : code === "GOOGLE_FAILED" ? "googleFailed" : undefined;
}
