# ── Stage 1: Build ───────────────────────────────────────────
FROM node:22-alpine AS builder
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci --ignore-scripts || npm install

COPY . .
RUN npx ng build --configuration=production

# ── Stage 2: Serve with nginx ────────────────────────────────
FROM nginx:alpine

# Replace entire nginx config
COPY nginx.conf /etc/nginx/nginx.conf

COPY --from=builder /app/dist/frontend/browser /usr/share/nginx/html

EXPOSE 80

