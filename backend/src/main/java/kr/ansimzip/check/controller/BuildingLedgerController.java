package kr.ansimzip.check.controller;

import kr.ansimzip.check.dto.BuildingLedgerResponse;
import kr.ansimzip.check.service.BuildingLedgerClient;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/building-ledgers")
public class BuildingLedgerController {
    private final BuildingLedgerClient client;

    public BuildingLedgerController(BuildingLedgerClient client) {
        this.client = client;
    }

    @GetMapping
    public ResponseEntity<BuildingLedgerResponse> get(
            @RequestParam String pnu,
            @RequestParam(defaultValue = "") String dong,
            @RequestParam(defaultValue = "") String ho) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(client.lookup(pnu, dong, ho));
    }
}
