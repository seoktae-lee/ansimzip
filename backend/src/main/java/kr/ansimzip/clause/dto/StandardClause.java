package kr.ansimzip.clause.dto;

public record StandardClause(
        String clauseCode, int order, String originalText, String source, String sourceUrl) {}
