import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { RouterProvider } from "react-router";
import "./index.css";
import "./i18n";
import { QueryProvider } from "./app/providers";
import { router } from "./app/router";
import { StartupScreenDismiss } from "./app/StartupScreenDismiss";

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <StartupScreenDismiss />
    <QueryProvider>
      <RouterProvider router={router} />
    </QueryProvider>
  </StrictMode>,
);
