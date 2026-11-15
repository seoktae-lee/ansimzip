import { useEffect } from "react";
import { Outlet } from "react-router";
import { AppHeader } from "@/components/app/AppHeader";
import { BottomTabBar } from "@/components/app/BottomTabBar";
import { LoginSheetProvider } from "./providers";
import { LanguageSync } from "./LanguageSync";
import { TaskSync } from "./TaskSync";
import { PushResync } from "./PushResync";

/**
 * 모든 화면의 바깥 틀. 모바일 기준이고, 넓은 화면에서는 가운데 480px 열로 보인다 (디자인시스템 4장).
 * 스크롤은 열 안의 main 이 맡는다 — 그래야 BottomCTA(sticky)가 탭바 바로 위에 붙는다.
 */
export function AppShell() {
  useEffect(() => {
    const startup = document.getElementById("startup-screen");
    if (!startup) return;

    let removal: number | undefined;
    let secondFrame: number | undefined;
    const firstFrame = window.requestAnimationFrame(() => {
      secondFrame = window.requestAnimationFrame(() => {
        startup.setAttribute("aria-hidden", "true");
        startup.classList.add("opacity-0", "pointer-events-none");
        removal = window.setTimeout(() => startup.remove(), 220);
      });
    });

    return () => {
      window.cancelAnimationFrame(firstFrame);
      if (secondFrame !== undefined) window.cancelAnimationFrame(secondFrame);
      if (removal !== undefined) window.clearTimeout(removal);
    };
  }, []);

  return (
    <LoginSheetProvider>
      <LanguageSync />
      <TaskSync />
      <PushResync />
      <div className="bg-ink mx-auto flex h-dvh max-w-[480px] flex-col">
        <Outlet />
      </div>
    </LoginSheetProvider>
  );
}

/** 탭 첫 화면(타임라인 · 쉬운 말 · 내 정보): 상단 로고 줄 + 하단 탭바 */
export function TabLayout() {
  return (
    <>
      <AppHeader />
      <main className="flex min-h-0 flex-1 flex-col overflow-y-auto">
        <Outlet />
      </main>
      <BottomTabBar />
    </>
  );
}

/** 단계 · 상세 화면: 탭바 없음. 상단 줄(StepHeader)은 각 화면이 그린다 */
export function DetailLayout() {
  return (
    <main className="flex min-h-0 flex-1 flex-col overflow-y-auto">
      <Outlet />
    </main>
  );
}
