# 프론트 이미지. React SPA 를 빌드해 nginx 가 정적 서빙하고 /api 는 백엔드로 넘긴다 (구성도의 nginx 박스).
#   docker build -t ansimzip-frontend frontend
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:1.27-alpine
COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx/app.conf /etc/nginx/snippets/ansimzip-app.conf
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80 443
