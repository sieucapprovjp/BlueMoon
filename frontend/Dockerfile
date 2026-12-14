# Frontend image: build the static site on Node 24, serve it with unprivileged nginx.
# Build context is frontend/. VITE_API_ORIGIN is baked into the bundle at build time and is public.
FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
ARG VITE_API_ORIGIN=http://localhost:8080
ENV VITE_API_ORIGIN=$VITE_API_ORIGIN
RUN npm run build

FROM nginxinc/nginx-unprivileged:stable-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
