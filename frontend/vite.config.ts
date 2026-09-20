import path from "node:path";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import { defineConfig } from "vite";

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    // "@/components/..." 처럼 절대 경로 import. tsconfig.app.json 의 paths 와 같이 맞춘다
    alias: { "@": path.resolve(__dirname, "./src") },
  },
  server: {
    port: 5173,
    // 개발 중 /api 요청은 백엔드(8080)로 넘긴다. 배포에서는 nginx 가 같은 역할 (infra/nginx)
    proxy: {
      "/api": { target: "http://localhost:8080", changeOrigin: true },
    },
  },
});
