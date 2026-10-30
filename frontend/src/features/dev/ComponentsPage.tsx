import { useState, type ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { ActionButton } from "@/components/app/ActionButton";
import { AppHeader } from "@/components/app/AppHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { BottomTabBar } from "@/components/app/BottomTabBar";
import { CheckResultCard } from "@/components/app/CheckResultCard";
import { FieldError } from "@/components/app/FieldError";
import { LinkCard } from "@/components/app/LinkCard";
import { LoadingSteps } from "@/components/app/LoadingSteps";
import { Logo, LogoIcon } from "@/components/app/Logo";
import { PdfUploadBox } from "@/components/app/PdfUploadBox";
import { PhaseToggle } from "@/components/app/PhaseToggle";
import { RegistryNotice } from "@/components/app/RegistryNotice";
import { StepHeader } from "@/components/app/StepHeader";
import { TimelineRail, type TimelineRailItem } from "@/components/app/TimelineRail";
import { formatDDay, formatShortDate } from "@/lib/dday";
import { useLoginSheet } from "@/lib/loginSheet";
import { formatKrw } from "@/lib/money";
import { registryJobRunningMock } from "@/mocks/job";
import { registryCheckMock } from "@/mocks/registry";
import { timelineAfterMock } from "@/mocks/timeline";
import type { Phase } from "@/types/api";

// 공용 컴포넌트 모음 (개발 모드에서만 /dev/components). 화면을 만들기 전에 여기서 모양을 고르고, PR 스크린샷도 여기서 찍는다.
export default function ComponentsPage() {
  const { t } = useTranslation();
  const loginSheet = useLoginSheet();
  const [phase, setPhase] = useState<Phase>("AFTER");
  const [file, setFile] = useState<File | null>(null);

  const railItems: TimelineRailItem[] = [
    ...timelineAfterMock.events.map((e) => ({
      id: e.id,
      kind: "event" as const,
      title: e.title ?? t(`eventType.${e.eventType}`),
      meta: `${formatShortDate(e.date)}${e.time ? ` ${e.time}` : ""}`,
    })),
    {
      id: "done",
      kind: "task",
      state: "done",
      title: t("task.LEASE_REPORT.title"),
      meta: t("taskStatus.DONE"),
    },
    ...timelineAfterMock.tasks.map((task, i) => ({
      id: task.taskCode,
      kind: "task" as const,
      state: i === 0 ? ("current" as const) : ("todo" as const),
      title: t(`task.${task.taskCode}.title`),
      meta: task.dueDate ? formatShortDate(task.dueDate) : undefined,
      trailing: <span className="font-display text-figure text-lime">{formatDDay(task.dDay)}</span>,
    })),
    {
      id: "skipped",
      kind: "task",
      state: "skipped",
      title: t("task.DEPOSIT_GUARANTEE.title"),
      meta: t("taskStatus.SKIPPED"),
    },
  ];

  return (
    <>
      <StepHeader context="개발 · 컴포넌트 모음" />
      <div className="flex flex-col gap-10 px-6 pb-8">
        <Section name="Logo">
          <div className="flex items-center gap-4">
            <LogoIcon size={64} />
            <Logo size={40} />
          </div>
        </Section>

        <Section name="AppHeader · BottomTabBar">
          <div className="border-line -mx-6 overflow-hidden border-y">
            <AppHeader />
            <BottomTabBar />
          </div>
        </Section>

        <Section name="StepHeader">
          <div className="border-line -mx-6 border-y">
            <StepHeader position={{ phase: "AFTER", order: 3, total: 5 }} onBack={() => {}} />
          </div>
        </Section>

        <Section name="PhaseToggle">
          <PhaseToggle value={phase} onChange={setPhase} currentPhase="DURING" />
        </Section>

        <Section name="TimelineRail">
          <TimelineRail items={railItems} />
        </Section>

        <Section name="ActionButton">
          <div className="flex flex-col gap-3">
            <ActionButton>{t("taskStatus.DONE")}</ActionButton>
            <ActionButton variant="secondary" size="sub">
              {t("taskStatus.SKIPPED")}
            </ActionButton>
            <ActionButton variant="check">확인 필요 (amber · 2-3 · 2-5 전용)</ActionButton>
            <ActionButton variant="violation">특약 위반 (coral · ③ 전용)</ActionButton>
            <ActionButton variant="kakao">{t("auth.kakao")}</ActionButton>
            <ActionButton loading>로딩</ActionButton>
          </div>
        </Section>

        <Section name="LinkCard">
          <div className="flex flex-col gap-3">
            <LinkCard linkKey="gov24" />
            <LinkCard linkKey="hikorea" />
          </div>
        </Section>

        <Section name="PdfUploadBox">
          <PdfUploadBox file={file} onChange={setFile} />
        </Section>

        <Section name="CheckResultCard · RegistryNotice">
          <div className="flex flex-col gap-3">
            <CheckResultCard title="근저당" result={registryCheckMock.mortgage.result}>
              {registryCheckMock.mortgage.count}건 · 채권최고액 합계{" "}
              <span className="font-display text-figure">
                {formatKrw(registryCheckMock.mortgage.maxClaimTotal)}
              </span>
            </CheckResultCard>
            <CheckResultCard title="압류 · 가압류" result={registryCheckMock.restriction.result}>
              새로 생긴 가압류 {registryCheckMock.restriction.newCount}건
            </CheckResultCard>
            <CheckResultCard title="새 근저당 (계약일 이후 접수)" result="VIOLATION">
              표준 특약 위반 소지 — ③ 화면에서만
            </CheckResultCard>
            <RegistryNotice />
          </div>
        </Section>

        <Section name="LoadingSteps">
          <LoadingSteps title="등기부를 읽고 있어요" steps={registryJobRunningMock.steps} />
        </Section>

        <Section name="FieldError">
          <div>
            <input
              className="border-fg bg-surface-2 text-body text-fg h-12 w-full rounded-md border px-4"
              defaultValue="12,000"
              aria-invalid
            />
            <FieldError reason="OUT_OF_RANGE" />
          </div>
        </Section>

        <Section name="LoginSheet">
          <ActionButton variant="secondary" onClick={loginSheet.open}>
            로그인 시트 열기
          </ActionButton>
        </Section>
      </div>
      <BottomCTA
        primary={{ label: "주 버튼 — 다음 한 가지" }}
        secondary={{ label: "보조 버튼" }}
        note="안내문 한 줄 · 저장하지 않아요"
      />
    </>
  );
}

function Section({ name, children }: { name: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-3">
      <h2 className="text-label text-fg-muted font-medium">{name}</h2>
      {children}
    </section>
  );
}
