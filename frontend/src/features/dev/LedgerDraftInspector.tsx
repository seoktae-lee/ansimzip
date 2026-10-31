import { Navigate, useLocation, useNavigate } from "react-router";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { useLedgerFlow } from "@/features/tasks/ledgerState";

/** 다음 화면에 전달된 값을 확인하는 개발 전용 표시. 대조 결과가 아니다. */
export default function LedgerDraftInspector() {
  const { draft, basePath } = useLedgerFlow();
  const navigate = useNavigate();
  const location = useLocation();
  if (!draft) return <Navigate to={`${basePath}${location.search}`} replace />;
  const back = () => navigate(`${basePath}${location.search}`);
  return (
    <>
      <StepHeader position={{ phase: "DURING", order: 4, total: 5 }} onBack={back} />
      <div className="px-6 py-4">
        <h1 className="text-heading font-bold">개발용 · 다음 화면 전달값</h1>
        <p className="text-label text-fg-muted mt-3">
          공식 서류 대조 결과가 아니며 서버에도 저장하지 않아요.
        </p>
        <pre
          data-ledger-draft
          className="bg-surface text-caption mt-4 overflow-x-auto rounded-lg p-4"
        >
          {JSON.stringify(draft, null, 2)}
        </pre>
      </div>
      <BottomCTA primary={{ label: "입력한 내용 수정", onClick: back }} />
    </>
  );
}
