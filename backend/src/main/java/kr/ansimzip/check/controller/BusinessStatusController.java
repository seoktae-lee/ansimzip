package kr.ansimzip.check.controller;

import jakarta.validation.Valid;
import kr.ansimzip.check.dto.BusinessStatusRequest;
import kr.ansimzip.check.dto.BusinessStatusResponse;
import kr.ansimzip.check.service.NtsBusinessClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/business-status")
public class BusinessStatusController {
    private final NtsBusinessClient client;

    public BusinessStatusController(NtsBusinessClient client) {
        this.client = client;
    }

    @PostMapping
    public ResponseEntity<BusinessStatusResponse> lookup(
            @Valid @RequestBody BusinessStatusRequest body) {
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .body(client.lookup(body.businessNumber()));
    }
}
