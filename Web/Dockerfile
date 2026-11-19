FROM node:22-alpine AS build
WORKDIR /web
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# Vite ghi địa chỉ API vào file JS lúc build: đổi VITE_API_URL thì build lại (docker compose up -d --build web)
ARG VITE_API_URL
RUN npm run build

FROM nginx:stable-alpine
COPY --from=build /web/dist /usr/share/nginx/html
