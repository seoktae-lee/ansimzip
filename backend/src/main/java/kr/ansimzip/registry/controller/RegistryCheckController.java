package kr.ansimzip.registry.controller;

import java.io.IOException;
import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.error.FieldErrorDto;
import kr.ansimzip.common.job.JobStatus;
import kr.ansimzip.common.job.dto.JobAcceptedResponse;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import kr.ansimzip.registry.service.RegistryCheckService;
import kr.ansimzip.registry.service.RegistryJudge;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 등기부 PDF 올리기 (API.md 8-7). 계약 전은 로그인 없이 된다. */
@RestController
@RequestMapping("/api/v1/registry-checks")
public class RegistryCheckController {

    private static final int MAX_NAME = 100;

    private final RegistryCheckService service;

    public RegistryCheckController(RegistryCheckService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<JobAcceptedResponse> submit(
            @RequestPart("file") MultipartFile file,
            @RequestParam("purpose") String purpose,
            @RequestParam(value = "landlordName", required = false) String landlordName,
            @RequestParam(value = "jibunAddress", required = false) String jibunAddress,
            @RequestParam(value = "dong", required = false) String dong,
            @RequestParam(value = "ho", required = false) String ho,
            @CurrentUser(required = false) Long userId)
            throws IOException {
        RegistryCheckPurpose p = parsePurpose(purpose);
        // 잔금 전 · 전입 다음 날은 계약 전 결과와 비교해야 해서 저장(V5)이 먼저 필요하다
        if (p != RegistryCheckPurpose.BEFORE_CONTRACT) {
            throw ApiException.invalid("purpose", FieldErrorDto.Reason.INVALID_FORMAT);
        }
        if (landlordName == null || landlordName.isBlank()) {
            throw ApiException.invalid("landlordName", FieldErrorDto.Reason.REQUIRED);
        }
        if (landlordName.length() > MAX_NAME) {
            throw ApiException.invalid("landlordName", FieldErrorDto.Reason.TOO_LONG);
        }
        byte[] pdf = file.getBytes();
        if (!isPdf(pdf)) {
            throw new ApiException(ErrorCode.REGISTRY_NOT_PDF);
        }
        String jobId =
                service.submit(
                        pdf,
                        new RegistryJudge.Input(p, landlordName, jibunAddress, dong, ho),
                        userId);
        return ResponseEntity.accepted().body(new JobAcceptedResponse(jobId, JobStatus.PENDING));
    }

    private static RegistryCheckPurpose parsePurpose(String value) {
        try {
            return RegistryCheckPurpose.valueOf(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.invalid("purpose", FieldErrorDto.Reason.INVALID_FORMAT);
        }
    }

    private static boolean isPdf(byte[] bytes) {
        return bytes.length >= 5
                && bytes[0] == '%'
                && bytes[1] == 'P'
                && bytes[2] == 'D'
                && bytes[3] == 'F'
                && bytes[4] == '-';
    }
}
