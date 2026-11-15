package kr.ansimzip.clause.dto;

import java.util.List;

/** job result. 입력 원문·근거·개인정보는 담지 않는다. */
public record ClauseCheckResult(List<Item> items, String requestMessage) {

    public record Item(String clauseCode, ClauseCheckStatus status) {}
}
