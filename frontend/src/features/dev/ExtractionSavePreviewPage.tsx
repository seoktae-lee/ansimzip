import { useSearchParams } from "react-router";
import SchedulePage from "@/features/schedule/SchedulePage";
import { extractionExample } from "@/mocks/scheduleExtraction";

/** 일반 경로와 분리해 실제 로그인·개발 DB로 저장 흐름을 확인한다. */
export default function ExtractionSavePreviewPage() {
  const [params, setParams] = useSearchParams();
  const view = params.get("view") ?? "full";
  const cards =
    view === "empty"
      ? []
      : view === "partial"
        ? extractionExample.filter((card) => card.field === "balanceDate")
        : extractionExample;
  return (
    <>
      <aside data-preview-controls className="bg-surface text-label m-6 space-y-3 rounded-lg p-4">
        <p>개발용 · 실제 저장 확인</p>
        <p>
          고정 예시예요. 입력한 대화를 분석하거나 전송하지 않아요. 확인하거나 수정 후 저장하면
          로그인한 계정의 실제 개발 DB에 날짜가 반영돼요.
        </p>
        <p>기존 추가 일정은 유지해요. 저장 없이 돌아가면 예시 날짜는 반영되지 않아요.</p>
        <label className="block">
          결과 예시
          <select
            aria-label="결과 예시"
            value={view}
            onChange={(event) => setParams({ view: event.target.value })}
            className="bg-surface-2 mt-2 min-h-11 w-full rounded-md px-3"
          >
            <option value="full">일정 4개</option>
            <option value="partial">잔금일만</option>
            <option value="empty">일정 없음</option>
          </select>
        </label>
      </aside>
      <SchedulePage key={view} exampleCards={cards} />
    </>
  );
}
