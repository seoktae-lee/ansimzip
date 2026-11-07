import { useNavigate } from "react-router";
import { useTranslation } from "react-i18next";
import type { ReactNode } from "react";
import { LandlordIdentity } from "./LandlordIdentity";
import { OwnerNameCheckForm } from "./OwnerNameCheckForm";
import { useOwnerNameCheck } from "./useOwnerNameCheck";

type Props = { saving: boolean; saveFeedback: ReactNode; onDone: () => void; onSkip: () => void };

export function LandlordIdentityCheck(completion: Props) {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const check = useOwnerNameCheck(completion.saving);
  return (
    <LandlordIdentity
      {...completion}
      registry={null}
      comparison={
        <OwnerNameCheckForm
          check={check}
          saving={completion.saving}
          label={t("identity.nameLabel")}
          privacy={t("identity.namePrivacy")}
          matchedText={t("identity.nameMatched")}
          matchLimit={t("identity.matchLimit")}
        />
      }
      comparisonResult={check.result}
      onBack={() => navigate("/timeline?phase=DURING")}
      onProxy={() => navigate("/tasks/PROXY_CHECK")}
      onDone={
        check.result?.ownerNameMatch === "MATCHED" && !check.pending && !check.blocked
          ? () => {
              if (check.canComplete()) completion.onDone();
            }
          : undefined
      }
    />
  );
}
