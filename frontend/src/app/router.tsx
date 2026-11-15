// 라우트 (API.md 10장). 담당자가 화면을 만들면 Placeholder 를 features/<폴더>/ 의 화면으로 바꿔 끼운다.
//   석태: timeline · tasks(계약 중) · schedule   동규: onboarding · easy · me
import { createBrowserRouter, Navigate, type RouteObject } from "react-router";
import { AppShell, DetailLayout, TabLayout } from "./AppShell";
import TimelinePage from "@/features/timeline/TimelinePage";
import { FirstRunRedirect } from "@/features/onboarding/FirstRunRedirect";
import LandlordIdentityPage from "@/features/tasks/LandlordIdentityPage";
import ProxyCheckPage from "@/features/tasks/ProxyCheckPage";

const devRoutes: RouteObject[] = import.meta.env.DEV
  ? [
      {
        path: "/dev/schedule-save",
        lazy: async () => ({
          Component: (await import("@/features/dev/ExtractionSavePreviewPage")).default,
        }),
      },
      {
        path: "/dev/login",
        lazy: async () => ({
          Component: (await import("@/features/dev/LoginPreviewPage")).default,
        }),
      },
      {
        path: "/dev/clauses",
        lazy: async () => ({
          Component: (await import("@/features/dev/ClausesPreviewPage")).default,
        }),
      },
      {
        path: "/dev/compare",
        lazy: async () => ({
          Component: (await import("@/features/dev/LedgerComparisonPreviewFlow")).default,
        }),
        children: [
          {
            index: true,
            lazy: async () => ({
              Component: (await import("@/features/dev/LedgerComparisonPreviewPage")).default,
            }),
          },
        ],
      },
      {
        path: "/dev/ledger",
        lazy: async () => ({
          Component: (await import("@/features/dev/LedgerInputPreviewFlow")).default,
        }),
        children: [
          {
            index: true,
            lazy: async () => ({
              Component: (await import("@/features/tasks/ContractLedgerInputPage")).default,
            }),
          },
          {
            path: "compare",
            lazy: async () => ({
              Component: (await import("@/features/dev/LedgerComparisonPreviewPage")).default,
            }),
          },
        ],
      },
      {
        path: "/dev/agent",
        lazy: async () => ({
          Component: (await import("@/features/dev/AgentPreviewPage")).default,
        }),
      },
      {
        path: "/dev/proxy",
        lazy: async () => ({
          Component: (await import("@/features/dev/ProxyPreviewPage")).default,
        }),
      },
      {
        path: "/dev/identity",
        lazy: async () => ({
          Component: (await import("@/features/dev/IdentityPreviewPage")).default,
        }),
      },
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
      // 처음 온 사람은 온보딩, 그 밖은 타임라인 (동규 onboarding/)
      { index: true, element: <FirstRunRedirect /> },
      {
        element: <TabLayout />,
        children: [
          { path: "/timeline", element: <TimelinePage /> },
          ...(import.meta.env.DEV
            ? [
                {
                  path: "/timeline/preview",
                  lazy: async () => ({
                    Component: (await import("@/features/dev/TimelinePreviewPage")).default,
                  }),
                },
              ]
            : []),
          {
            path: "/easy",
            lazy: async () => ({ Component: (await import("@/features/easy/EasyPage")).default }),
          },
          {
            path: "/me",
            lazy: async () => ({ Component: (await import("@/features/me/MePage")).default }),
          },
        ],
      },
      {
        element: <DetailLayout />,
        children: [
          {
            path: "/onboarding",
            lazy: async () => ({
              Component: (await import("@/features/onboarding/OnboardingPage")).default,
            }),
          },
          { path: "/tasks/LANDLORD_IDENTITY", element: <LandlordIdentityPage /> },
          { path: "/tasks/PROXY_CHECK", element: <ProxyCheckPage /> },
          {
            path: "/tasks/AGENT_LICENSE",
            lazy: async () => ({
              Component: (await import("@/features/tasks/AgentLicensePage")).default,
            }),
          },
          {
            path: "/tasks/CONTRACT_LEDGER_MATCH",
            lazy: async () => ({
              Component: (await import("@/features/tasks/ContractLedgerFlow")).default,
            }),
            children: [
              {
                index: true,
                lazy: async () => ({
                  Component: (await import("@/features/tasks/ContractLedgerInputPage")).default,
                }),
              },
              {
                path: "compare",
                lazy: async () => ({
                  Component: (await import("@/features/tasks/ContractLedgerComparePage")).default,
                }),
              },
            ],
          },
          {
            path: "/tasks/STANDARD_CLAUSE",
            lazy: async () => ({
              Component: (await import("@/features/tasks/StandardClausePage")).default,
            }),
          },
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
            path: "/tasks/RENT_CONVERSION",
            lazy: async () => ({
              Component: (await import("@/features/before/RentConversionPage")).default,
            }),
          },
          {
            path: "/tasks/DEFAULTER_LIST",
            lazy: async () => ({
              Component: (await import("@/features/before/DefaulterListPage")).default,
            }),
          },
          {
            path: "/tasks/LANDLORD_TAX",
            lazy: async () => ({
              Component: (await import("@/features/before/LandlordTaxPage")).default,
            }),
          },
          {
            // 계약 후 할 일 상세. 그 밖의 코드는 이 화면이 준비 중 안내를 보여 준다
            path: "/tasks/:taskCode",
            lazy: async () => ({
              Component: (await import("@/features/after/AfterTaskPage")).default,
            }),
          },
          {
            path: "/notifications",
            lazy: async () => ({
              Component: (await import("@/features/notifications/NotificationsPage")).default,
            }),
          },
          {
            path: "/schedule",
            lazy: async () => ({
              Component: (await import("@/features/schedule/SchedulePage")).default,
            }),
          },
          {
            path: "/me/withdraw",
            lazy: async () => ({
              Component: (await import("@/features/me/WithdrawPage")).default,
            }),
          },
          ...devRoutes,
        ],
      },
      ...(import.meta.env.DEV
        ? [
            {
              lazy: async () => ({
                Component: (await import("@/features/dev/SchedulePreviewFlow")).default,
              }),
              children: [
                {
                  element: <DetailLayout />,
                  children: [
                    {
                      path: "/dev/schedule",
                      lazy: async () => ({
                        Component: (await import("@/features/dev/SchedulePreviewPage")).default,
                      }),
                    },
                    {
                      path: "/dev/schedule-auto",
                      lazy: async () => ({
                        Component: (await import("@/features/dev/ScheduleAutoPreviewPage")).default,
                      }),
                    },
                  ],
                },
                {
                  element: <TabLayout />,
                  children: [
                    {
                      path: "/timeline/manual-preview",
                      lazy: async () => ({
                        Component: (await import("@/features/dev/ManualTimelinePreview")).default,
                      }),
                    },
                  ],
                },
              ],
            },
          ]
        : []),
      { path: "*", element: <Navigate to="/timeline" replace /> },
    ],
  },
]);
