package kr.ansimzip.common.job;

/** 작업 본문이 진행 상황을 알릴 때 쓴다. 로딩 화면의 체크리스트(등기부 4단계)가 이 값을 그대로 보여준다. */
public interface JobContext {

    String jobId();

    /** 이 단계를 진행 중으로, 앞 단계는 끝난 것으로 표시한다. submit 때 넘긴 단계 코드만 쓸 수 있다. */
    void startStep(String stepCode);
}
