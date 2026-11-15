package kr.ansimzip.clause.controller;

import java.util.List;
import kr.ansimzip.clause.dto.StandardClause;
import kr.ansimzip.clause.service.StandardClauseCatalog;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/standard-clauses")
public class StandardClauseController {
    private final StandardClauseCatalog catalog;

    public StandardClauseController(StandardClauseCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<StandardClause> get() {
        return catalog.all();
    }
}
