package kr.ansimzip.registry.service;

import java.util.List;
import kr.ansimzip.common.job.JobFailedException;
import kr.ansimzip.common.job.JobResult;
import kr.ansimzip.common.job.JobService;
import kr.ansimzip.common.job.JobType;
import kr.ansimzip.registry.domain.RegistrySnapshot;
import kr.ansimzip.registry.parser.RegistryParseException;
import kr.ansimzip.registry.parser.RegistryParseResult;
import kr.ansimzip.registry.parser.RegistryPdfParser;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 등기부 분석을 job 으로 돌린다 (API.md 8-7, 2-4).
 *
 * <p>PDF 는 메모리에서만 읽고 어디에도 쓰지 않는다. 작업이 끝나면(성공 · 실패 모두) 바이트 배열 참조를 놓아 버린다(#108).
 *
 * <ul>
 *   <li>비로그인(계약 전만): 결과를 job {@code result} 로만 주고 저장하지 않는다
 *   <li>로그인: 판단에 필요한 값만 저장(V5)하고 job {@code resultId} 를 준다. 화면은 {@code GET /registry-checks/{id}} 로
 *       읽는다
 * </ul>
 */
@Service
public class RegistryCheckService {

    /** 로딩 화면 체크리스트 (API.md 2-4 등기부 4단계) */
    static final List<String> STEPS = List.of("ADDRESS", "OWNERSHIP", "MORTGAGE", "RESTRICTION");

    private final JobService jobService;
    private final RegistryCheckStore store;
    private final OwnerNameHasher hasher;
    private final JsonMapper json;

    public RegistryCheckService(
            JobService jobService,
            RegistryCheckStore store,
            OwnerNameHasher hasher,
            JsonMapper json) {
        this.jobService = jobService;
        this.store = store;
        this.hasher = hasher;
        this.json = json;
    }

    public String submit(byte[] pdf, RegistryJudge.Input input, Long userId) {
        RegistryJudge.Input filled = userId == null ? input : withContractAddress(input, userId);
        PdfHolder holder = new PdfHolder(pdf);
        return jobService.submit(
                JobType.REGISTRY_CHECK,
                userId,
                STEPS,
                ctx -> {
                    try {
                        ctx.startStep("ADDRESS");
                        RegistryParseResult parsed = RegistryPdfParser.parse(holder.take());
                        ctx.startStep("OWNERSHIP");
                        ctx.startStep("MORTGAGE");
                        ctx.startStep("RESTRICTION");
                        if (userId == null) {
                            return JobResult.body(RegistryJudge.judge(parsed, filled));
                        }
                        RegistrySnapshot snapshot = RegistryJudge.snapshot(parsed, filled, hasher);
                        return JobResult.saved(store.save(userId, snapshot));
                    } catch (RegistryParseException e) {
                        throw new JobFailedException(e.errorCode());
                    } finally {
                        holder.take(); // 실패해도 원본을 들고 있지 않는다
                    }
                });
    }

    /** 주소를 안 넣었으면 내 계약에 저장된 주소 · 동 · 호로 대조한다(8-7). 둘 다 없으면 그대로 두어 주소 카드가 확인 필요가 된다. */
    private RegistryJudge.Input withContractAddress(RegistryJudge.Input input, long userId) {
        if (input.jibunAddress() != null && !input.jibunAddress().isBlank()) {
            return input;
        }
        String saved = store.contractAddress(userId);
        if (saved == null) {
            return input;
        }
        JsonNode address = json.readTree(saved);
        return new RegistryJudge.Input(
                input.purpose(),
                input.landlordName(),
                text(address, "jibunAddress"),
                text(address, "dong"),
                text(address, "ho"));
    }

    private static String text(JsonNode node, String key) {
        JsonNode value = node.get(key);
        return value == null || value.isNull() ? null : value.asString();
    }

    /** 작업 람다가 PDF 바이트를 끝까지 붙잡지 않게 한 번 꺼내면 비운다. */
    private static final class PdfHolder {
        private byte[] pdf;

        PdfHolder(byte[] pdf) {
            this.pdf = pdf;
        }

        synchronized byte[] take() {
            byte[] out = pdf;
            pdf = null;
            return out;
        }
    }
}
