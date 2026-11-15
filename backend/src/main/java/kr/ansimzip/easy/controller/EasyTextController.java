package kr.ansimzip.easy.controller;

import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.error.FieldErrorDto;
import kr.ansimzip.easy.dto.EasyTextMode;
import kr.ansimzip.easy.dto.EasyTextResponse;
import kr.ansimzip.easy.dto.EasyTextUsageResponse;
import kr.ansimzip.easy.service.EasyTextQuota;
import kr.ansimzip.easy.service.EasyTextService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

/** 쉬운 말 (API.md 8-10). 로그인한 사람만 쓴다(무료 한도 안에서 하루 횟수를 사람마다 세려고). */
@RestController
@RequestMapping("/api/v1/easy-texts")
public class EasyTextController {

    private final EasyTextService service;
    private final EasyTextQuota quota;

    public EasyTextController(EasyTextService service, EasyTextQuota quota) {
        this.service = service;
        this.quota = quota;
    }

    @PostMapping
    public ResponseEntity<EasyTextResponse> convert(
            @CurrentUser Long userId, @RequestBody JsonNode body) {
        if (body == null || !body.isObject())
            throw ApiException.invalid("text", FieldErrorDto.Reason.REQUIRED);
        EasyTextMode mode = mode(body.path("mode"));
        JsonNode textNode = body.path("text");
        if (!textNode.isString() || textNode.asString().isBlank())
            throw ApiException.invalid("text", FieldErrorDto.Reason.REQUIRED);
        String text = textNode.asString().strip();
        if (text.codePointCount(0, text.length()) > EasyTextService.MAX_TEXT)
            throw new ApiException(ErrorCode.TEXT_TOO_LONG);
        String language = language(body.path("language"));
        return noStore(service.convert(userId, mode, text, language));
    }

    @GetMapping("/usage")
    public ResponseEntity<EasyTextUsageResponse> usage(@CurrentUser Long userId) {
        return noStore(new EasyTextUsageResponse(quota.dailyPerUser(), quota.remaining(userId)));
    }

    private static EasyTextMode mode(JsonNode node) {
        if (!node.isString()) throw ApiException.invalid("mode", FieldErrorDto.Reason.REQUIRED);
        try {
            return EasyTextMode.valueOf(node.asString());
        } catch (IllegalArgumentException e) {
            throw ApiException.invalid("mode", FieldErrorDto.Reason.INVALID_FORMAT);
        }
    }

    /** 없으면 한국어 */
    private static String language(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) return "ko";
        if (!node.isString() || !EasyTextService.LANGUAGES.contains(node.asString()))
            throw ApiException.invalid("language", FieldErrorDto.Reason.INVALID_FORMAT);
        return node.asString();
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate()).body(body);
    }
}
