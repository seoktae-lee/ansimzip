package kr.ansimzip.registry.parser;

/**
 * 등기부 PDF 한 개를 읽은 결과. 요약 페이지와 본문을 따로 읽어 둘 다 돌려준다. 어느 쪽을 쓸지는 명세(API.md 8-7)가 정한다.
 *
 * @param summary "주요 등기사항 요약" 페이지가 없으면 null
 * @param body 전부증명서 본문(갑구·을구)이 없으면 null
 */
public record RegistryParseResult(RegistrySource summary, RegistrySource body) {}
