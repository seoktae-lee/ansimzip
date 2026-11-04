import ContractLedgerFlow from "@/features/tasks/ContractLedgerFlow";
import { comparisonDraft } from "@/mocks/ledgerComparison";
export default function LedgerComparisonPreviewFlow() {
  return (
    <ContractLedgerFlow
      initialDraft={comparisonDraft}
      basePath="/dev/compare"
      searchScope="preview-comparison"
    />
  );
}
