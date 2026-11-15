import { Bell, CalendarDays } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { Logo } from "./Logo";

/** 탭 첫 화면 상단 줄: 왼쪽 로고, 오른쪽 알림 설정 · 일정관리 (API.md 10장, 알림_API.md) */
export function AppHeader() {
  const { t } = useTranslation();
  return (
    <header className="flex h-14 items-center justify-between px-6">
      <Logo size={32} />
      <div className="flex items-center gap-2">
        <Link
          to="/notifications"
          aria-label={t("notifications.open")}
          className="bg-surface text-fg inline-flex size-11 items-center justify-center rounded-full"
        >
          <Bell className="text-lime size-4" aria-hidden />
        </Link>
        <Link
          to="/schedule"
          className="bg-surface text-label text-fg inline-flex h-11 items-center gap-1.5 rounded-full px-4 font-semibold"
        >
          <CalendarDays className="text-lime size-4" aria-hidden />
          {t("app.schedule")}
        </Link>
      </div>
    </header>
  );
}
