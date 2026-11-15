package kr.ansimzip.clause.service;

import java.io.IOException;
import java.util.*;
import kr.ansimzip.clause.dto.StandardClause;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class StandardClauseCatalog {
    static final String SOURCE_URL = "https://www.moj.go.kr/bbs/moj/118/575868/artclView.do";
    private final List<StandardClause> clauses;

    public StandardClauseCatalog(JsonMapper mapper) {
        // 원문 자료가 손상되면 가짜 목록으로 계속 서비스하지 않고 기동 단계에서 발견한다.
        try (var input = new ClassPathResource("clauses/standard-clauses.json").getInputStream()) {
            clauses = validated(mapper.readValue(input, StandardClause[].class));
        } catch (IOException e) {
            throw new IllegalStateException("Standard clause resource unavailable", e);
        }
    }

    public List<StandardClause> all() {
        return clauses;
    }

    static List<StandardClause> validated(StandardClause[] input) {
        if (input == null || input.length == 0) throw invalid();
        Set<String> codes = new HashSet<>();
        Set<Integer> orders = new HashSet<>();
        for (var clause : input) {
            if (clause == null
                    || clause.clauseCode() == null
                    || !clause.clauseCode().matches("[A-Z][A-Z0-9_]+")
                    || !codes.add(clause.clauseCode())
                    || clause.order() < 1
                    || !orders.add(clause.order())
                    || clause.originalText() == null
                    || clause.originalText().isBlank()
                    || clause.source() == null
                    || clause.source().isBlank()
                    || !SOURCE_URL.equals(clause.sourceUrl())) throw invalid();
        }
        return Arrays.stream(input).sorted(Comparator.comparingInt(StandardClause::order)).toList();
    }

    private static IllegalStateException invalid() {
        return new IllegalStateException("Invalid standard clause catalog");
    }
}
