package kr.ansimzip.registry.parser;

/**
 * 등기부 PDF 한 개를 읽은 결과. 요약 페이지와 본문을 따로 읽어 둘 다 돌려준다. 어느 쪽을 쓸지는 명세(API.md 8-7)가 정한다.
 *
 * @param summary "주요 등기사항 요약" 페이지가 없으면 null
 * @param body 전부증명서 본문(갑구·을구)이 없으면 null
 * @param uniqueNo 부동산 고유번호(예: "1101-2006-012345", 숫자만 14자리로 둔다). 잔금 전 · 전입 다음 날 결과를 같은 집의 계약 전 결과와
 *     비교하려고 읽는다. 저장할 땐 해시만 남긴다. 못 읽으면 null
 */
public record RegistryParseResult(RegistrySource summary, RegistrySource body, String uniqueNo) {

    public RegistryParseResult(RegistrySource summary, RegistrySource body) {
        this(summary, body, null);
    }
}
