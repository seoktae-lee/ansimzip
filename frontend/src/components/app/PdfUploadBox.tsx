import { FileText, Lock } from "lucide-react";
import { useId, useState, type ChangeEvent } from "react";
import { useTranslation } from "react-i18next";
import { cn } from "@/lib/utils";

const MAX_BYTES = 10 * 1024 * 1024;

type Props = {
  file: File | null;
  onChange: (file: File | null) => void;
  disabled?: boolean;
};

/**
 * 등기부 PDF 고르기 (API.md 8-7). PDF 여부와 10MB 제한을 먼저 화면에서 걸러서 서버 왕복을 줄인다.
 * 서버도 같은 검사를 한다(REGISTRY_NOT_PDF · FILE_TOO_LARGE). 실패 문구에 신호색을 쓰지 않는다.
 */
export function PdfUploadBox({ file, onChange, disabled }: Props) {
  const { t } = useTranslation();
  const inputId = useId();
  const [error, setError] = useState<string | null>(null);

  const handleChange = (e: ChangeEvent<HTMLInputElement>) => {
    const picked = e.target.files?.[0] ?? null;
    e.target.value = ""; // 같은 파일을 다시 골라도 change 가 오게
    if (!picked) return;
    if (picked.type !== "application/pdf" && !picked.name.toLowerCase().endsWith(".pdf")) {
      setError(t("upload.notPdf"));
      return;
    }
    if (picked.size > MAX_BYTES) {
      setError(t("upload.tooLarge"));
      return;
    }
    setError(null);
    onChange(picked);
  };

  return (
    <div className="flex flex-col gap-2">
      <label
        htmlFor={inputId}
        className={cn(
          "flex min-h-36 cursor-pointer flex-col items-center justify-center gap-2 rounded-lg border-2 border-dashed p-5 text-center",
          file ? "border-lime bg-surface" : "border-line bg-surface",
          disabled && "pointer-events-none opacity-40",
        )}
      >
        <FileText className={cn("size-8", file ? "text-lime" : "text-fg-muted")} aria-hidden />
        {file ? (
          <>
            <span className="text-body text-fg font-semibold break-all">{file.name}</span>
            <span className="text-label text-fg-muted">
              {(file.size / 1024 / 1024).toFixed(1)}MB · {t("upload.change")}
            </span>
          </>
        ) : (
          <>
            <span className="text-heading text-fg font-bold">{t("upload.choose")}</span>
            <span className="text-label text-fg-muted">{t("upload.hint")}</span>
          </>
        )}
        <input
          id={inputId}
          type="file"
          accept="application/pdf,.pdf"
          className="sr-only"
          onChange={handleChange}
          disabled={disabled}
        />
      </label>
      {error && (
        <p role="alert" className="text-label text-fg">
          {error}
        </p>
      )}
      <p className="text-caption text-fg-dim flex items-center gap-1.5">
        <Lock className="size-3.5" aria-hidden />
        {t("upload.privacy")}
      </p>
    </div>
  );
}
