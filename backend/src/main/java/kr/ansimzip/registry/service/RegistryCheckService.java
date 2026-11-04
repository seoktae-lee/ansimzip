package kr.ansimzip.registry.service;

import java.util.List;
import kr.ansimzip.common.job.JobFailedException;
import kr.ansimzip.common.job.JobResult;
import kr.ansimzip.common.job.JobService;
import kr.ansimzip.common.job.JobType;
import kr.ansimzip.registry.parser.RegistryParseException;
import kr.ansimzip.registry.parser.RegistryParseResult;
import kr.ansimzip.registry.parser.RegistryPdfParser;
import org.springframework.stereotype.Service;

/**
 * 등기부 분석을 job 으로 돌린다 (API.md 8-7, 2-4).
 *
 * <p>PDF 는 메모리에서만 읽고 어디에도 쓰지 않는다. 작업이 끝나면(성공 · 실패 모두) 바이트 배열 참조를 놓아 버린다(#108). 지금은 저장하지 않는 흐름만 있다:
 * 결과는 job {@code result} 로만 나간다. 로그인 사용자 저장(V5)은 다음 PR.
 */
@Service
public class RegistryCheckService {

    /** 로딩 화면 체크리스트 (API.md 2-4 등기부 4단계) */
    static final List<String> STEPS = List.of("ADDRESS", "OWNERSHIP", "MORTGAGE", "RESTRICTION");

    private final JobService jobService;

    public RegistryCheckService(JobService jobService) {
        this.jobService = jobService;
    }

    public String submit(byte[] pdf, RegistryJudge.Input input, Long userId) {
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
                        return JobResult.body(RegistryJudge.judge(parsed, input));
                    } catch (RegistryParseException e) {
                        throw new JobFailedException(e.errorCode());
                    } finally {
                        holder.take(); // 실패해도 원본을 들고 있지 않는다
                    }
                });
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
