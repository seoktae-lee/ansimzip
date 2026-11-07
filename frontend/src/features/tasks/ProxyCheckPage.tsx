import type { ReactNode } from "react";
import { useNavigate } from "react-router";
import { useTranslation } from "react-i18next";
import { TaskCompletionBoundary } from "./TaskCompletionBoundary";
import { ProxyCheck } from "./ProxyCheck";
import { OwnerNameCheckForm } from "./OwnerNameCheckForm";
import { useOwnerNameCheck } from "./useOwnerNameCheck";

type Controls = {
  saving: boolean;
  saveFeedback: ReactNode;
  onDone: () => void;
  onSkip: () => void;
};

export default function ProxyCheckPage() {
  return (
    <TaskCompletionBoundary taskCode="PROXY_CHECK">
      {(completion) => <ProxyWorkspace {...completion} />}
    </TaskCompletionBoundary>
  );
}

function ProxyWorkspace(completion: Controls) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const check = useOwnerNameCheck(completion.saving);
  return (
    <ProxyCheck
      {...completion}
      registryName={null}
      comparisonResult={check.result}
      comparison={
        <>
          <p className="text-caption text-fg-muted mb-3">{t("proxy.accountCheckScope")}</p>
          <OwnerNameCheckForm
            check={check}
            saving={completion.saving}
            id="proxy-account-name"
            label={t("proxy.accountLabel")}
            privacy={t("proxy.accountNamePrivacy")}
            matchedText={t("proxy.accountNameMatched")}
            matchLimit={t("proxy.accountMatchLimit")}
            mismatchText={t("proxy.notMatched")}
            showBasis
            offerRegistryUpload
          />
        </>
      }
      onVisitorChange={check.reset}
      identityHref="/tasks/LANDLORD_IDENTITY"
      onDone={
        check.result?.ownerNameMatch === "MATCHED" && !check.pending && !check.blocked
          ? () => {
              if (check.canComplete()) completion.onDone();
            }
          : undefined
      }
      onNext={() => navigate("/tasks/AGENT_LICENSE")}
      onBack={() => navigate("/timeline?phase=DURING")}
    />
  );
}
