// 라우트 (API.md 10장). 담당자가 화면을 만들면 Placeholder 를 features/<폴더>/ 의 화면으로 바꿔 끼운다.
//   석태: timeline · tasks(계약 중) · schedule   동규: onboarding · easy · me
import { createBrowserRouter, Navigate, type RouteObject } from "react-router";
import { AppShell, DetailLayout, TabLayout } from "./AppShell";
import { Placeholder } from "./Placeholder";

const devRoutes: RouteObject[] = import.meta.env.DEV
  ? [
      {
        path: "/dev/health",
        lazy: async () => ({ Component: (await import("@/features/dev/HealthPage")).default }),
      },
      {
        path: "/dev/components",
        lazy: async () => ({ Component: (await import("@/features/dev/ComponentsPage")).default }),
      },
    ]
  : [];

export const router = createBrowserRouter([
  {
    element: <AppShell />,
    children: [
      { index: true, element: <Navigate to="/timeline" replace /> },
      {
        element: <TabLayout />,
        children: [
          {
            path: "/timeline",
            lazy: async () => ({
              Component: (await import("@/features/before/TimelineEntryPage")).default,
            }),
          },
          { path: "/easy", element: <Placeholder name="쉬운 말" owner="동규" /> },
          { path: "/me", element: <Placeholder name="내 정보" owner="동규" /> },
        ],
      },
      {
        element: <DetailLayout />,
        children: [
          { path: "/onboarding", element: <Placeholder name="온보딩" owner="동규" /> },
          {
            path: "/tasks/REGISTRY_BEFORE_CONTRACT",
            lazy: async () => ({
              Component: (await import("@/features/before/RegistryBeforeContractPage")).default,
            }),
          },
          {
            path: "/tasks/DEPOSIT_RATIO",
            lazy: async () => ({
              Component: (await import("@/features/before/HousingPricePage")).default,
            }),
          },
          {
            path: "/tasks/DEFAULTER_LIST",
            lazy: async () => ({
              Component: (await import("@/features/before/DefaulterListPage")).default,
            }),
          },
          {
            path: "/tasks/:taskCode",
            element: <Placeholder name="할 일 상세" owner="석태(계약 중) · 동규(계약 전·후)" />,
          },
          { path: "/schedule", element: <Placeholder name="일정관리" owner="석태" /> },
          { path: "/me/withdraw", element: <Placeholder name="회원 탈퇴" owner="동규" /> },
          ...devRoutes,
        ],
      },
      { path: "*", element: <Navigate to="/timeline" replace /> },
    ],
  },
]);
