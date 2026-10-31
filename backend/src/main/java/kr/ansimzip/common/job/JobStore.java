package kr.ansimzip.common.job;

import java.util.Optional;

/** 작업 저장소. 운영은 {@link RedisJobStore}, 테스트는 메모리 구현을 쓴다. */
public interface JobStore {

    void save(Job job);

    Optional<Job> find(String jobId);
}
