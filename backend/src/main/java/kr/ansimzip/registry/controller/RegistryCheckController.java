package kr.ansimzip.registry.controller;

import java.io.IOException;
import java.util.List;
import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.error.FieldErrorDto;
import kr.ansimzip.common.job.JobStatus;
import kr.ansimzip.common.job.dto.JobAcceptedResponse;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import kr.ansimzip.registry.dto.OwnerMatchRequest;
import kr.ansimzip.registry.dto.OwnerMatchResponse;
import kr.ansimzip.registry.dto.RegistryCheckResponse;
import kr.ansimzip.registry.service.RegistryCheckService;
import kr.ansimzip.registry.service.RegistryCheckStore;
import kr.ansimzip.registry.service.RegistryJudge;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 등기부 PDF 올리기 · 저장한 결과 보기 (API.md 8-7). 계약 전 올리기는 로그인 없이 된다. */
@RestController
@RequestMapping("/api/v1/registry-checks")
public class RegistryCheckController {

    private static final int MAX_NAME = 100;

    private final RegistryCheckService service;
    private final RegistryCheckStore store;

    public RegistryCheckController(RegistryCheckService service, RegistryCheckStore store) {
        this.service = service;
        this.store = store;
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
        boolean beforeContract = p == RegistryCheckPurpose.BEFORE_CONTRACT;
        // 잔금 전 · 전입 다음 날은 저장한 계약 전 결과와 비교하므로 로그인이 필요하다 (8-7)
        if (!beforeContract && userId == null) {
            throw new ApiException(ErrorCode.AUTH_REQUIRED);
        }
        if (beforeContract && (landlordName == null || landlordName.isBlank())) {
            throw ApiException.invalid("landlordName", FieldErrorDto.Reason.REQUIRED);
        }
        if (landlordName != null && landlordName.length() > MAX_NAME) {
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

    /** 계약 중 1번 집주인 본인 확인 (8-7). 내 등기부와 비교한 결과라 결과 조회처럼 캐시하지 않는다 */
    @PostMapping(value = "/owner-match", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OwnerMatchResponse> ownerMatch(
            @RequestBody OwnerMatchRequest body, @CurrentUser Long userId) {
        String name = body == null ? null : body.name();
        if (name == null || name.isBlank()) {
            throw ApiException.invalid("name", FieldErrorDto.Reason.REQUIRED);
        }
        if (name.length() > MAX_NAME) {
            throw ApiException.invalid("name", FieldErrorDto.Reason.TOO_LONG);
        }
        return noStore(store.ownerMatch(userId, name));
    }

    /** 내 등기부 결과라 브라우저 · 중간 서버에 남기지 않는다 */
    @GetMapping("/{id}")
    public ResponseEntity<RegistryCheckResponse> get(
            @PathVariable long id, @CurrentUser Long userId) {
        return noStore(store.get(userId, id));
    }

    @GetMapping
    public ResponseEntity<List<RegistryCheckResponse>> list(
            @RequestParam("purpose") String purpose, @CurrentUser Long userId) {
        return noStore(store.list(userId, parsePurpose(purpose)));
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).body(body);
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
