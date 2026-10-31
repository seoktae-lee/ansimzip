import { Navigate, useNavigate } from "react-router";
import { useTranslation } from "react-i18next";
import { StepHeader } from "@/components/app/StepHeader";
import { BottomCTA } from "@/components/app/BottomCTA";
import { Placeholder } from "@/app/Placeholder";
import { useLedgerFlow } from "./ledgerState";

/** 시안11은 다음 단위. 입력값은 유지하되 공식 대조 결과를 만들어 표시하지 않는다. */
export default function ContractLedgerComparePage() {
  const { t } = useTranslation();
  const { draft, basePath } = useLedgerFlow();
  const navigate = useNavigate();
  if (!draft) return <Navigate to={basePath} replace />;
  return (
    <>
      <StepHeader
        position={{ phase: "DURING", order: 4, total: 5 }}
        onBack={() => navigate(basePath)}
      />
      <Placeholder name={t("ledgerInput.comparisonTitle")} owner="석태" />
      <BottomCTA primary={{ label: t("ledgerInput.edit"), onClick: () => navigate(basePath) }} />
    </>
  );
}
