import { useEffect, useRef, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { useNavigate, useSearchParams } from "react-router";
import { useMe } from "@/lib/api/auth";
import { isApiError } from "@/lib/api";
import { getManualSchedule, manualScheduleKey, putManualSchedule } from "@/lib/api/manualSchedule";
import { contractKey, getCurrentContract, patchCurrentContract } from "@/lib/api/contracts";
import { useLoginSheet } from "@/lib/loginSheet";
import { ActionButton } from "@/components/app/ActionButton";
import { ManualSchedule, type ScheduleMode } from "./ManualSchedule";
import { scheduleDraft, scheduleWrite } from "./storageModel";
import { ExtractionResult } from "./ExtractionResult";
import type { ExtractionCard } from "./extractionModel";
import { parseScheduleMode, type ManualScheduleDraft } from "./manualModel";
import type { ManualScheduleResponse } from "@/types/api";
import { extractSchedule } from "@/lib/api/scheduleExtractions";
import {
  conditionsFromContract,
  conditionsPatch,
  emptyConditions,
  type ConditionsDraft,
} from "./conditionsModel";
type Props = { exampleCards?: ExtractionCard[] };
export default function SchedulePage({ exampleCards }: Props) {
  const me = useMe();
  // 계정이 바뀌면 확인 전 초안을 다음 사용자에게 넘기지 않는다.
  return <ScheduleWorkspace key={me.data?.id ?? "guest"} me={me} exampleCards={exampleCards} />;
}
function ScheduleWorkspace({ me, exampleCards }: Props & { me: ReturnType<typeof useMe> }) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  // 주소에 남겨서 로그인 복귀 · 새로고침 뒤에도 보던 탭을 유지한다.
  const [params, setParams] = useSearchParams();
  const mode = parseScheduleMode(params.get("mode"));
  function setMode(next: ScheduleMode) {
    setParams(
      (previous) => {
        const search = new URLSearchParams(previous);
        if (next === "manual") search.set("mode", "manual");
        else search.delete("mode");
        return search;
      },
      { replace: true },
    );
  }
  const [failure, setFailure] = useState<"conflict" | "invalid" | "conditions" | null>(null);
  const login = useLoginSheet();
  const [result, setResult] = useState(false);
  const [editing, setEditing] = useState<ManualScheduleDraft | null>(null);
  const [cards, setCards] = useState<ExtractionCard[] | null>(null);
  const [extractionBase, setExtractionBase] = useState<ManualScheduleResponse | null>(null);
  const pending = useRef<AbortController | null>(null);
  useEffect(() => {
    const clear = () => {
      pending.current?.abort();
      setCards(null);
      setExtractionBase(null);
      setResult(false);
      setEditing(null);
    };
    window.addEventListener("pagehide", clear);
    return () => {
      pending.current?.abort();
      window.removeEventListener("pagehide", clear);
    };
  }, []);
  // 날짜 저장 뒤 화면이 새 revision으로 다시 그려져도 저장 못 한 조건 입력을 잃지 않게 둔다.
  const [pendingConditions, setPendingConditions] = useState<ConditionsDraft | null>(null);
  const client = useQueryClient();
  const notice = useRef<HTMLElement>(null);
  // 저장 버튼은 화면 아래에 있으므로 위쪽 안내가 보이도록 옮긴다.
  useEffect(() => {
    if (failure === "conflict" || failure === "conditions")
      notice.current?.scrollIntoView({ block: "start" });
  }, [failure]);
  const query = useQuery({
    queryKey: manualScheduleKey(me.data?.id),
    queryFn: getManualSchedule,
    enabled: Boolean(me.data),
    retry: false,
    refetchOnWindowFocus: false,
  });
  const contract = useQuery({
    queryKey: contractKey(me.data?.id),
    queryFn: getCurrentContract,
    enabled: Boolean(me.data) && mode === "manual" && !exampleCards,
    retry: false,
    refetchOnWindowFocus: false,
  });
  // 예시 결과 확인 흐름(/dev/schedule-save)은 날짜만 다룬다.
  const withConditions = !exampleCards;
  // 계약 조회는 수동 탭에서만 켜진다. 꺼진 조회도 isPending이라 자동 탭(붙여넣기)까지 막지 않게 탭으로 가른다.
  const waitContract = withConditions && mode === "manual";
  const access = me.isPending
    ? "loading"
    : me.isError
      ? "error"
      : !me.data
        ? "guest"
        : query.isPending || (waitContract && contract.isPending)
          ? "loading"
          : query.isError || (waitContract && contract.isError)
            ? "error"
            : "member";
  async function save(draft: ManualScheduleDraft, conditions?: ConditionsDraft) {
    const ownerId = me.data?.id;
    const revision = extractionBase?.revision ?? query.data?.revision;
    if (ownerId === undefined || revision === undefined) throw new Error("Schedule unavailable");
    setFailure(null);
    let datesSaved = false;
    try {
      // 날짜 PUT을 먼저 보내 내가 연 화면 기준의 409 검사를 받는다. 날짜가 충돌하면 조건도 보내지 않는다.
      const saved = await putManualSchedule(scheduleWrite(draft, revision));
      datesSaved = true;
      const patch = conditions && contract.data ? conditionsPatch(conditions, contract.data) : {};
      if (Object.keys(patch).length) {
        try {
          client.setQueryData(contractKey(ownerId), await patchCurrentContract(patch));
        } catch (error) {
          setPendingConditions(conditions ?? null);
          setEditing(null);
          setFailure("conditions");
          client.setQueryData(manualScheduleKey(ownerId), saved);
          throw error;
        }
      }
      setPendingConditions(null);
      client.setQueryData(manualScheduleKey(ownerId), saved);
      // PUT 성공은 되돌리지 않는다. 다음 화면의 재조회 실패와 구분한다.
      await client.invalidateQueries({ queryKey: manualScheduleKey(ownerId), refetchType: "none" });
      // 입주일·금액이 바뀌면 법정 기한·적용 대상이 달라진다.
      await client.invalidateQueries({ queryKey: ["timeline", ownerId] });
      navigate("/timeline?phase=DURING");
    } catch (error) {
      // 조건 PATCH 실패는 안쪽에서 "conditions"로 표시했다. 날짜 오류로 덮어쓰지 않는다.
      if (!datesSaved) {
        if (isApiError(error, "SCHEDULE_CHANGED")) setFailure("conflict");
        else if (isApiError(error, "VALIDATION_FAILED")) setFailure("invalid");
      }
      throw error;
    }
  }
  const saveErrorText = failure
    ? t(
        failure === "conflict"
          ? "scheduleStorage.conflict"
          : failure === "conditions"
            ? "scheduleStorage.conditionsFailed"
            : "scheduleStorage.invalid",
      )
    : undefined;
  return (
    <>
      {failure === "conflict" && (
        <aside
          ref={notice}
          role="alert"
          className="bg-surface text-label m-6 space-y-3 rounded-lg p-4"
        >
          <p>{t("scheduleStorage.conflict")}</p>
          <ActionButton
            variant="secondary"
            size="sub"
            loading={query.isFetching}
            onClick={async () => {
              const result = await query.refetch();
              if (result.isSuccess) {
                setEditing(null);
                setExtractionBase(null);
                setCards(null);
                setResult(false);
                setFailure(null);
              }
            }}
          >
            {t("scheduleStorage.reload")}
          </ActionButton>
          <p className="text-caption text-fg-muted">{t("scheduleStorage.reloadNote")}</p>
        </aside>
      )}
      {failure === "conditions" && (
        // 날짜 저장으로 입력 화면이 다시 그려져도 남도록 바깥에 둔다.
        <aside ref={notice} role="alert" className="bg-surface text-label m-6 rounded-lg p-4">
          {t("scheduleStorage.conditionsFailed")}
        </aside>
      )}
      {result && (exampleCards || cards) && (extractionBase || query.data) ? (
        <ExtractionResult
          key={(extractionBase ?? query.data)!.revision}
          cards={exampleCards ?? cards!}
          live={!exampleCards}
          base={scheduleDraft((extractionBase ?? query.data)!)}
          onBack={() => setResult(false)}
          onConfirm={save}
          onEdit={(draft) => {
            setEditing(draft);
            setMode("manual");
            setResult(false);
          }}
          onEmptyEdit={() => {
            setMode("manual");
            setResult(false);
          }}
          saveNote={t(exampleCards ? "extractionStorage.note" : "extractionStorage.liveNote")}
          saveErrorText={saveErrorText}
        />
      ) : (
        <ManualSchedule
          key={`${query.data?.revision ?? "loading"}-${editing ? "edit" : "base"}-${
            !withConditions
              ? ""
              : contract.data
                ? (contract.data.updatedAt ?? "new")
                : me.isSuccess && !me.data
                  ? "guest"
                  : "wait"
          }`}
          mode={mode}
          liveExtraction={!exampleCards}
          onModeChange={(next) => {
            pending.current?.abort();
            setMode(next);
            if (next === "auto") setEditing(null);
          }}
          onPreviewCheck={
            exampleCards && query.data && !query.isError
              ? async () => {
                  setFailure(null);
                  setResult(true);
                }
              : !exampleCards && query.data
                ? async (text) => {
                    if (pending.current && !pending.current.signal.aborted) return;
                    const controller = new AbortController();
                    pending.current = controller;
                    const base = query.data;
                    try {
                      const found = await extractSchedule(text, controller.signal);
                      if (!controller.signal.aborted && base) {
                        setFailure(null);
                        setExtractionBase(base);
                        setCards(
                          found.map((card) => ({
                            ...card,
                            title: t(`scheduleManual.fields.${card.field}`),
                            evidence: t("extraction.liveEvidence"),
                          })),
                        );
                        setResult(true);
                      }
                    } finally {
                      controller.abort();
                    }
                  }
                : undefined
          }
          pasteAccess={access}
          onPasteRetry={() => {
            if (me.isError) void me.refetch();
            else void query.refetch();
          }}
          access={access}
          initialDraft={editing ?? (query.data ? scheduleDraft(query.data) : undefined)}
          initialConditions={
            !withConditions
              ? undefined
              : (pendingConditions ??
                (contract.data
                  ? conditionsFromContract(contract.data)
                  : // 비로그인도 날짜 칸처럼 빈 칸을 보여 주고, 누르면 로그인 시트를 연다.
                    me.isSuccess && !me.data
                    ? emptyConditions()
                    : undefined))
          }
          onBack={() => navigate("/timeline?phase=DURING")}
          onLogin={login.open}
          onRetry={() => {
            if (me.isError) void me.refetch();
            else {
              if (query.isError) void query.refetch();
              if (withConditions && contract.isError) void contract.refetch();
            }
          }}
          saveNote={
            me.data
              ? t(exampleCards ? "extractionStorage.note" : "scheduleStorage.note")
              : undefined
          }
          saveErrorText={saveErrorText}
          onSave={me.data && query.data ? save : undefined}
        />
      )}
    </>
  );
}
