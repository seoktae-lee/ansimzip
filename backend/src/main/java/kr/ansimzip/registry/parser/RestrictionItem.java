package kr.ansimzip.registry.parser;

import java.time.LocalDate;

/** 말소되지 않은 압류·가압류·경매개시결정·임차권등기 한 건. 권리자 이름은 담지 않는다. */
public record RestrictionItem(
        RestrictionType type,
        RegistrySection section,
        String rankNo,
        LocalDate receiptDate,
        String receiptNo) {}
