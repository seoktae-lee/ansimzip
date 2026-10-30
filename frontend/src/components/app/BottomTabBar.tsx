import { CalendarCheck, MessageSquareText, User } from "lucide-react";
import { useTranslation } from "react-i18next";
import { NavLink } from "react-router";
import { cn } from "@/lib/utils";

const TABS = [
  { to: "/timeline", key: "tab.timeline", icon: CalendarCheck },
  { to: "/easy", key: "tab.easy", icon: MessageSquareText },
  { to: "/me", key: "tab.me", icon: User },
] as const;

/** 하단 탭 3개: 타임라인 · 쉬운 말 · 내 정보. 활성 탭만 lime (디자인시스템 5장) */
export function BottomTabBar() {
  const { t } = useTranslation();
  return (
    <nav className="border-line bg-ink border-t pb-[env(safe-area-inset-bottom)]">
      <ul className="grid grid-cols-3">
        {TABS.map(({ to, key, icon: Icon }) => (
          <li key={to}>
            <NavLink
              to={to}
              className={({ isActive }) =>
                cn(
                  "text-caption flex h-16 flex-col items-center justify-center gap-1",
                  isActive ? "text-lime" : "text-fg-muted",
                )
              }
            >
              <Icon className="size-6" aria-hidden />
              {t(key)}
            </NavLink>
          </li>
        ))}
      </ul>
    </nav>
  );
}
