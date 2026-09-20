import { useEffect, useState } from "react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { api, ApiError, type Health } from "@/lib/api";

// 개발 환경 확인용 첫 화면. 프론트 → /api 프록시 → Spring → Postgres/Flyway 가 다 이어졌는지 한눈에 본다.
// 실제 화면은 docs/공모전/화면 시안 순서대로 이 자리를 대체한다.
export default function App() {
  const [health, setHealth] = useState<Health | null>(null);
  const [error, setError] = useState<string | null>(null);

  const check = () => {
    api<Health>("/health")
      .then((h) => {
        setHealth(h);
        setError(null);
      })
      .catch((e: unknown) => {
        setHealth(null);
        setError(
          e instanceof ApiError ? `${e.status} ${e.message}` : "백엔드에 연결할 수 없어요 (8080)",
        );
      });
  };

  // 첫 진입 시 서버 상태 동기화 — 이 자리에서는 effect 가 맞다
  // oxlint-disable-next-line react/set-state-in-effect
  useEffect(check, []);

  const ok = (v: string | undefined, good: string) => (v === good ? "default" : "destructive");

  return (
    <main className="mx-auto flex min-h-dvh max-w-md flex-col gap-6 px-6 py-16">
      <h1 className="text-4xl font-black tracking-tight">
        ansim<span className="text-brand-lime">.zip</span>
      </h1>
      <p className="text-muted-foreground">개발 환경 확인 화면</p>

      <Card>
        <CardHeader>
          <CardTitle>백엔드 · DB 연결</CardTitle>
        </CardHeader>
        <CardContent className="flex flex-col gap-3">
          <Row
            label="프론트 → /api 프록시"
            ok={health ? "default" : "destructive"}
            text={health ? "연결됨" : (error ?? "확인 중")}
          />
          <Row label="Spring Boot" ok={ok(health?.status, "UP")} text={health?.status ?? "-"} />
          <Row
            label="PostgreSQL"
            ok={ok(health?.database, "connected")}
            text={health?.database ?? "-"}
          />
          <Row
            label="Flyway 마이그레이션"
            ok={ok(health?.migration, "applied")}
            text={health?.migration ?? "-"}
          />
          <p className="text-muted-foreground text-xs">{health?.time}</p>
          <Button onClick={check} className="bg-brand-lime text-brand-ink hover:bg-brand-lime/90">
            다시 확인
          </Button>
        </CardContent>
      </Card>
    </main>
  );
}

function Row({ label, ok, text }: { label: string; ok: "default" | "destructive"; text: string }) {
  return (
    <div className="flex items-center justify-between">
      <span className="text-sm">{label}</span>
      <Badge variant={ok}>{text}</Badge>
    </div>
  );
}
