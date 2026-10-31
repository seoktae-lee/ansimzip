package kr.ansimzip.common.job;

/** 백그라운드에서 돌릴 작업 본문. 단계 표시는 {@link JobContext#startStep}, 결과는 {@link JobResult} 로 돌려준다. */
@FunctionalInterface
public interface JobWork {

    JobResult run(JobContext context) throws Exception;
}
