package kr.ansimzip.clause.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import kr.ansimzip.clause.service.StandardClauseCatalog;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(StandardClauseController.class)
@Import(StandardClauseCatalog.class)
class StandardClauseControllerTest {
    @Autowired MockMvc mvc;

    @Test
    void servesThreeActualClausesWithoutLoginOrExternalServices() throws Exception {
        mvc.perform(get("/api/v1/standard-clauses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].clauseCode").value("NO_NEW_MORTGAGE_UNTIL_MOVE_IN"))
                .andExpect(jsonPath("$[2].order").value(3))
                .andExpect(
                        jsonPath("$[0].sourceUrl")
                                .value("https://www.moj.go.kr/bbs/moj/118/575868/artclView.do"));
    }
}
