package kr.ansimzip.contract.controller;

import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.contract.dto.ContractResponse;
import kr.ansimzip.contract.service.ContractService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1/contracts/current")
public class ContractController {
    private final ContractService service;

    public ContractController(ContractService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ContractResponse> get(@CurrentUser Long userId) {
        return ok(service.get(userId));
    }

    // 보낸 키와 null(삭제)을 구분해야 해서 record 대신 JsonNode로 받는다.
    @PatchMapping
    public ResponseEntity<ContractResponse> patch(
            @CurrentUser Long userId, @RequestBody JsonNode body) {
        return ok(service.patch(userId, body));
    }

    private static ResponseEntity<ContractResponse> ok(ContractResponse body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).body(body);
    }
}
