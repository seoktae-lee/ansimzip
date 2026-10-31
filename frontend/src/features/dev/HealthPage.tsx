import { useQuery } from "@tanstack/react-query";
import { ActionButton } from "@/components/app/ActionButton";
import { StepHeader } from "@/components/app/StepHeader";
import { api, ApiError } from "@/lib/api";
import { cn } from "@/lib/utils";
import type { HealthResponse } from "@/types/api";

// 개발 환경 확인 화면 (개발 모드에서만). 프론트 → /api 프록시 → Spring → Postgres/Flyway 가 다 이어졌는지 본다.
export default function HealthPage() {
  const { data, error, refetch, isFetching } = useQuery({
    queryKey: ["dev", "health"],
    queryFn: () => api<HealthResponse>("/health"),
    retry: false,
  });
  const proxyText = data
    ? "연결됨"
    : error instanceof ApiError
      ? `${error.status} ${error.message}`
      : error
        ? "백엔드에 연결할 수 없어요 (8080)"
        : "확인 중";

  return (
    <>
      <StepHeader context="개발 · 서버 상태" />
      <div className="flex flex-col gap-3 px-6 pb-8">
        <h1 className="font-display text-title text-fg">백엔드 · DB 연결</h1>
        <section className="bg-surface flex flex-col gap-3 rounded-lg p-5">
          <Row label="프론트 → /api 프록시" ok={!!data} text={proxyText} />
          <Row label="Spring Boot" ok={data?.status === "UP"} text={data?.status ?? "-"} />
          <Row
            label="PostgreSQL"
            ok={data?.database === "connected"}
            text={data?.database ?? "-"}
          />
          <Row
            label="Flyway 마이그레이션"
            ok={data?.migration === "applied"}
            text={data?.migration ?? "-"}
          />
          <p className="text-caption text-fg-dim">{data?.time}</p>
        </section>
        <ActionButton loading={isFetching} onClick={() => void refetch()}>
          다시 확인
        </ActionButton>
      </div>
    </>
  );
}

function Row({ label, ok, text }: { label: string; ok: boolean; text: string }) {
  return (
    <div className="flex items-center justify-between gap-3">
      <span className="text-body text-fg">{label}</span>
      <span
        className={cn(
          "text-label rounded-sm px-2 py-1 font-semibold",
          ok ? "bg-lime text-ink" : "bg-surface-2 text-fg-muted",
        )}
      >
        {text}
      </span>
    </div>
  );
}
